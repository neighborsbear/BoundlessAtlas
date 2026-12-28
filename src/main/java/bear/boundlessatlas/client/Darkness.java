package bear.boundlessatlas.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

/** Floors near the player on which monsters can appear at night. */
final class Darkness {
    private static final int RADIUS = 24;
    private static final int HEIGHT = 6;
    /** Pairs of x and z. */
    static List<int[]> dark = List.of();

    private Darkness() {
    }

    static void tick(LocalPlayer player) {
        if (player.tickCount % 10 != 0) return;
        Level level = player.level();
        List<int[]> found = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = player.getBlockX() - RADIUS; x <= player.getBlockX() + RADIUS; x++) {
            for (int z = player.getBlockZ() - RADIUS; z <= player.getBlockZ() + RADIUS; z++) {
                for (int y = player.getBlockY() + HEIGHT; y >= player.getBlockY() - HEIGHT; y--) {
                    pos.set(x, y, z);
                    if (!level.getBlockState(pos).isValidSpawn(level, pos, EntityType.ZOMBIE)) continue;
                    pos.move(0, 1, 0);
                    if (level.getBlockState(pos).isCollisionShapeFullBlock(level, pos) || !level.getFluidState(pos).isEmpty()) continue;
                    if (level.getBrightness(LightLayer.BLOCK, pos) == 0) found.add(new int[]{x, z});
                    break;
                }
            }
        }
        dark = found;
    }
}
