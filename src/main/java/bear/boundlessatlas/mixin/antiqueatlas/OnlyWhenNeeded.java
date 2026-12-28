package bear.boundlessatlas.mixin.antiqueatlas;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Applies these mixins only to an Antique Atlas made for the old UnionLib that runs with a new one. */
public final class OnlyWhenNeeded implements IMixinConfigPlugin {
    private boolean needed;

    @Override
    public void onLoad(String mixinPackage) {
        ModFileInfo atlas = LoadingModList.get().getModFileById("antiqueatlas");
        ModFileInfo library = LoadingModList.get().getModFileById("unionlib");
        needed = atlas != null && library != null
                && Files.exists(library.getFile().findResource("com", "stereowalker", "unionlib", "insert", "InsertHandler$InsertWrapper.class"))
                && mentions(atlas.getFile().findResource("hunternif", "mc", "impl", "atlas", "AntiqueAtlasClientSegment.class"), "EmptyHandler$EmptyInsert");
    }

    private static boolean mentions(Path file, String name) {
        try {
            return Files.exists(file) && new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1).contains(name);
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        return needed;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> mine, Set<String> others) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {
    }

    @Override
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
    }
}
