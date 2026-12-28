package bear.boundlessatlas.locator;

import java.io.IOException;
import java.lang.reflect.Field;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.neoforged.fml.loading.moddiscovery.ModFile;
import net.neoforged.fml.loading.moddiscovery.ModInfo;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IDependencyLocator;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFile;
import net.neoforged.neoforgespi.locating.ModFileInfoParser;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Antique Atlas 8.0.1 refuses to start with UnionLib 12.1 or later. The mod inside this jar makes the two fit, so the
 * upper limit is lifted here, before the versions are compared. The lower limit stays.
 */
public final class NewerUnionLib implements IDependencyLocator {
    private static final Logger LOGGER = LoggerFactory.getLogger("Boundless Atlas");

    @Override
    public void scanMods(List<IModFile> files, IDiscoveryPipeline pipeline) {
        for (IModFile file : files) {
            boolean atlas = file.getModInfos().stream().anyMatch(mod -> mod.getModId().equals("antiqueatlas"));
            if (atlas && madeForOldLibrary(file)) lift(file);
        }
    }

    /** A later Antique Atlas that moved on by itself is left alone. */
    private static boolean madeForOldLibrary(IModFile file) {
        Path type = file.findResource("hunternif", "mc", "impl", "atlas", "AntiqueAtlasClientSegment.class");
        try {
            return Files.exists(type) && new String(Files.readAllBytes(type), StandardCharsets.ISO_8859_1).contains("EmptyHandler$EmptyInsert");
        } catch (IOException e) {
            return false;
        }
    }

    /** The game reads the description of a mod again after this, so the change is made part of the reading. */
    private static void lift(IModFile file) {
        try {
            Field field = ModFile.class.getDeclaredField("parser");
            field.setAccessible(true);
            ModFileInfoParser parser = (ModFileInfoParser) field.get(file);
            field.set(file, (ModFileInfoParser) read -> {
                IModFileInfo info = parser.build(read);
                if (info != null) info.getMods().forEach(NewerUnionLib::lift);
                return info;
            });
            LOGGER.info("Antique Atlas may use any UnionLib from its lowest supported version on");
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("Antique Atlas will only start with the UnionLib version it asks for", e);
        }
    }

    private static void lift(IModInfo mod) {
        List<IModInfo.ModVersion> dependencies = new ArrayList<>();
        for (IModInfo.ModVersion dependency : mod.getDependencies()) {
            dependencies.add(dependency.getModId().equals("unionlib") ? new Lifted(dependency, withoutUpperLimit(dependency.getVersionRange())) : dependency);
        }
        try {
            Field field = ModInfo.class.getDeclaredField("dependencies");
            field.setAccessible(true);
            field.set(mod, List.copyOf(dependencies));
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("Antique Atlas will only start with the UnionLib version it asks for", e);
        }
    }

    private static VersionRange withoutUpperLimit(VersionRange range) {
        try {
            if (range.getRestrictions().isEmpty() || range.getRestrictions().get(0).getLowerBound() == null) return range;
            return VersionRange.createFromVersionSpec("[" + range.getRestrictions().get(0).getLowerBound() + ",)");
        } catch (InvalidVersionSpecificationException e) {
            return range;
        }
    }

    private record Lifted(IModInfo.ModVersion original, VersionRange range) implements IModInfo.ModVersion {
        @Override
        public String getModId() {
            return original.getModId();
        }

        @Override
        public VersionRange getVersionRange() {
            return range;
        }

        @Override
        public IModInfo.DependencyType getType() {
            return original.getType();
        }

        @Override
        public Optional<String> getReason() {
            return original.getReason();
        }

        @Override
        public IModInfo.Ordering getOrdering() {
            return original.getOrdering();
        }

        @Override
        public IModInfo.DependencySide getSide() {
            return original.getSide();
        }

        @Override
        public void setOwner(IModInfo owner) {
            original.setOwner(owner);
        }

        @Override
        public IModInfo getOwner() {
            return original.getOwner();
        }

        @Override
        public Optional<URL> getReferralURL() {
            return original.getReferralURL();
        }
    }
}
