package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.survey.Pin;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class Minimap {
    private static final int MARGIN = 7;

    private Minimap() {
    }

    static void changeZoom(int change) {
        Config.MINIMAP_ZOOM.set(MapPainter.clampZoom(Config.MINIMAP_ZOOM.get() + change));
        Config.MINIMAP_ZOOM.save();
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        UUID survey = ClientMaps.active;
        if (survey == null || player == null || !Config.MINIMAP.get() || minecraft.options.hideGui || minecraft.getDebugOverlay().showDebugScreen()
                || minecraft.screen instanceof AtlasScreen) return;
        int size = Config.MINIMAP_SIZE.get();
        Config.Corner corner = Config.MINIMAP_CORNER.get();
        boolean leftSide = corner == Config.Corner.TOP_LEFT || corner == Config.Corner.BOTTOM_LEFT;
        boolean topSide = corner == Config.Corner.TOP_LEFT || corner == Config.Corner.TOP_RIGHT;
        int labelHeight = Config.MINIMAP_COORDINATES.get() ? 11 : 0;
        int x = leftSide ? MARGIN : graphics.guiWidth() - size - MARGIN;
        int y = topSide ? MARGIN : graphics.guiHeight() - size - labelHeight - MARGIN;
        // Effect icons keep the top right corner to themselves.
        if (corner == Config.Corner.TOP_RIGHT && !player.getActiveEffects().isEmpty()) {
            boolean harmful = player.getActiveEffects().stream().anyMatch(e -> !e.getEffect().value().isBeneficial());
            y += harmful ? 52 : 26;
        }
        int zoom = MapPainter.clampZoom(Config.MINIMAP_ZOOM.get());
        float partial = delta.getGameTimeDeltaPartialTick(false);
        double px = Mth.lerp(partial, player.xo, player.getX());
        double pz = Mth.lerp(partial, player.zo, player.getZ());
        ResourceLocation dim = player.level().dimension().location();
        MapPainter.frame(graphics, x, y, size, size);
        MapPainter.paper(graphics, x, y, size, size);
        MapPainter.paint(graphics, survey, dim, x, y, size, size, px, pz, zoom);
        double scale = MapPainter.pixelsPerBlock(zoom) / MapPainter.guiScale();
        double centerX = x + size / 2d;
        double centerY = y + size / 2d;
        Net.SurveyMeta meta = ClientMaps.meta(survey);
        if (meta != null) {
            for (Pin pin : meta.pins()) {
                if (!pin.dim().equals(dim)) continue;
                double dx = (pin.x() + 0.5 - px) * scale;
                double dz = (pin.z() + 0.5 - pz) * scale;
                if (Math.abs(dx) > size / 2d - 4 || Math.abs(dz) > size / 2d - 4) continue;
                Icons.pin(graphics, centerX + dx, centerY + dz, pin.style());
            }
        }
        Icons.player(graphics, centerX, centerY, player.getViewYRot(partial));
        if (labelHeight > 0) {
            String text = player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ();
            graphics.drawCenteredString(minecraft.font, text, x + size / 2, y + size + 5, 0xFFFFFFFF);
        }
    }
}
