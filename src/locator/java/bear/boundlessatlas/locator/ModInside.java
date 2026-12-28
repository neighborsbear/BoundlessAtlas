package bear.boundlessatlas.locator;

import java.net.URI;
import java.net.URISyntaxException;
import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.Map;
import net.neoforged.fml.ModLoadingException;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFileCandidateLocator;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;

/**
 * Hands over the mod packed inside this jar. A jar that takes part in finding mods, as {@link NewerUnionLib} makes this
 * one do, is not looked at as a mod itself.
 */
public final class ModInside implements IModFileCandidateLocator {
    @Override
    public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
        try {
            Path packed = Path.of(ModInside.class.getResource("/META-INF/boundless_atlas/mod.jar").toURI());
            URI uri = new URI("jij:" + packed.toAbsolutePath().toUri().getRawSchemeSpecificPart()).normalize();
            FileSystem files = FileSystems.newFileSystem(uri, Map.of("packagePath", packed));
            pipeline.addPath(files.getPath("/"), ModFileDiscoveryAttributes.DEFAULT, IncompatibleFileReporting.ERROR);
        } catch (URISyntaxException | IOException e) {
            throw new ModLoadingException(ModLoadingIssue.error("fml.modloadingissue.technical_error", "Boundless Atlas could not be unpacked").withCause(e));
        }
    }

    @Override
    public String toString() {
        return "Boundless Atlas";
    }
}
