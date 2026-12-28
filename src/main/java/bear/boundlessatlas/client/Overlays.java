package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import bear.boundlessatlas.survey.Layers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.WorldgenRandom;

/** Thin things on top of the land: chunk borders, claims, slime chunks, darkness and the way walked. */
final class Overlays {
    private static final int MOST_CHUNKS = 128;

    private Overlays() {
    }

    /**
     * Draws around the origin of the pose, which stands for the given centre.
     *
     * @param scale GUI units per block
     * @param reach half the width and height of what can be seen, in GUI units
     */
    static void draw(GuiGraphics graphics, ResourceLocation dim, double centerX, double centerZ, double scale, double reachX, double reachZ, boolean live) {
        int cx0 = Mth.floor(centerX - reachX / scale) >> 4;
        int cz0 = Mth.floor(centerZ - reachZ / scale) >> 4;
        int cx1 = Mth.floor(centerX + reachX / scale) >> 4;
        int cz1 = Mth.floor(centerZ + reachZ / scale) >> 4;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 1);
        if (cx1 - cx0 <= MOST_CHUNKS && cz1 - cz0 <= MOST_CHUNKS) {
            if (live && Config.LIGHT.get()) {
                for (int[] at : Darkness.dark) box(graphics, at[0], at[1], at[0] + 1, at[1] + 1, centerX, centerZ, scale, 0x70FF2020);
            }
            if (Config.SLIMES.get()) slimes(graphics, dim, centerX, centerZ, scale, cx0, cz0, cx1, cz1);
            if (Compat.CLAIMS && Config.CLAIMS.get()) claims(graphics, dim, centerX, centerZ, scale, cx0, cz0, cx1, cz1);
        }
        if (Config.GRID.get()) {
            // Whole regions once single chunks would be a blur.
            int step = scale * 16 >= 5 ? 1 : 32;
            if (scale * 16 * step >= 5) {
                for (int cx = Math.ceilDiv(cx0, step) * step; cx <= cx1 + 1; cx += step) {
                    int x = (int) Math.round((cx * 16d - centerX) * scale);
                    graphics.fill(x, (int) -reachZ, x + 1, (int) reachZ, cx % 32 == 0 ? 0x90000000 : 0x40000000);
                }
                for (int cz = Math.ceilDiv(cz0, step) * step; cz <= cz1 + 1; cz += step) {
                    int y = (int) Math.round((cz * 16d - centerZ) * scale);
                    graphics.fill((int) -reachX, y, (int) reachX, y + 1, cz % 32 == 0 ? 0x90000000 : 0x40000000);
                }
            }
        }
        if (Config.TRAIL.get()) {
            for (Trail.Point point : Trail.POINTS) {
                double x = (point.x() - centerX) * scale;
                double y = (point.z() - centerZ) * scale;
                if (!point.dim().equals(Layers.base(dim)) || Math.abs(x) > reachX || Math.abs(y) > reachZ) continue;
                int px = (int) Math.round(x);
                int py = (int) Math.round(y);
                graphics.fill(px - 1, py - 1, px + 1, py + 1, 0xFFC0281E);
            }
        }
        graphics.pose().popPose();
    }

    private static void box(GuiGraphics graphics, int x0, int z0, int x1, int z1, double centerX, double centerZ, double scale, int color) {
        graphics.fill((int) Math.round((x0 - centerX) * scale), (int) Math.round((z0 - centerZ) * scale),
                (int) Math.round((x1 - centerX) * scale), (int) Math.round((z1 - centerZ) * scale), color);
    }

    private static void slimes(GuiGraphics graphics, ResourceLocation dim, double centerX, double centerZ, double scale, int cx0, int cz0, int cx1, int cz1) {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null || !Layers.base(dim).equals(Level.OVERWORLD.location())) return;
        long seed = server.overworld().getSeed();
        for (int cz = cz0; cz <= cz1; cz++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                if (WorldgenRandom.seedSlimeChunk(cx, cz, seed, 987234911L).nextInt(10) == 0) box(graphics, cx * 16, cz * 16, cx * 16 + 16, cz * 16 + 16, centerX, centerZ, scale, 0x5040E040);
            }
        }
    }

    private static void claims(GuiGraphics graphics, ResourceLocation dim, double centerX, double centerZ, double scale, int cx0, int cz0, int cx1, int cz1) {
        int width = cx1 - cx0 + 1;
        ClaimsLink.Claim[] above = new ClaimsLink.Claim[width];
        for (int cz = cz0 - 1; cz <= cz1; cz++) {
            ClaimsLink.Claim before = null;
            int y = (int) Math.round((cz * 16d - centerZ) * scale);
            int yEnd = (int) Math.round((cz * 16d + 16 - centerZ) * scale);
            for (int i = 0; i < width; i++) {
                ClaimsLink.Claim claim = ClaimsLink.at(dim, cx0 + i, cz);
                int x = (int) Math.round(((cx0 + i) * 16d - centerX) * scale);
                int xEnd = (int) Math.round(((cx0 + i) * 16d + 16 - centerX) * scale);
                if (claim != null) graphics.fill(x, y, xEnd, yEnd, 0x50000000 | claim.color());
                if (i > 0 && !same(claim, before)) graphics.fill(x, y, x + 1, yEnd, 0xFF000000 | (claim == null ? before : claim).color());
                if (!same(claim, above[i])) graphics.fill(x, y, xEnd, y + 1, 0xFF000000 | (claim == null ? above[i] : claim).color());
                above[i] = before = claim;
            }
        }
    }

    private static boolean same(ClaimsLink.Claim a, ClaimsLink.Claim b) {
        return a == null ? b == null : a.same(b);
    }
}
