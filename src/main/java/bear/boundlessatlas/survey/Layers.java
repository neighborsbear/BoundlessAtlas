package bear.boundlessatlas.survey;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;

/** Caves are kept as a second map beneath the one of their dimension, under a name of its own. */
public final class Layers {
    private static final String CAVE = "/cave";

    private Layers() {
    }

    public static boolean isCave(ResourceLocation dim) {
        return dim.getPath().endsWith(CAVE);
    }

    public static ResourceLocation cave(ResourceLocation dim) {
        return isCave(dim) ? dim : dim.withSuffix(CAVE);
    }

    /** The dimension itself. */
    public static ResourceLocation base(ResourceLocation dim) {
        return isCave(dim) ? dim.withPath(p -> p.substring(0, p.length() - CAVE.length())) : dim;
    }

    /** Worlds under a roof show the cavern around the player anyway. */
    public static boolean underground(Player player) {
        Level level = player.level();
        if (level.dimensionType().hasCeiling() || !level.dimensionType().hasSkyLight()) return false;
        BlockPos eye = BlockPos.containing(player.getEyePosition());
        return level.isInWorldBounds(eye) && level.getBrightness(LightLayer.SKY, eye) == 0
                && eye.getY() < level.getHeight(Heightmap.Types.WORLD_SURFACE, eye.getX(), eye.getZ()) - 3;
    }
}
