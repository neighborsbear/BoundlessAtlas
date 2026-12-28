package bear.boundlessatlas.client;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

/** Where the player walked since joining. */
final class Trail {
    private static final int KEPT = 4096;
    private static final int STEP = 6;

    record Point(ResourceLocation dim, int x, int z) {
    }

    static final Deque<Point> POINTS = new ArrayDeque<>();

    private Trail() {
    }

    static void tick(LocalPlayer player) {
        Point last = POINTS.peekLast();
        ResourceLocation dim = player.level().dimension().location();
        int x = player.getBlockX();
        int z = player.getBlockZ();
        if (last != null && last.dim.equals(dim) && Math.abs(last.x - x) < STEP && Math.abs(last.z - z) < STEP) return;
        POINTS.addLast(new Point(dim, x, z));
        if (POINTS.size() > KEPT) POINTS.removeFirst();
    }
}
