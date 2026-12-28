package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

final class Minimap {
    private static final int MARGIN = 7;
    private static final int[] FRAME = {0xFF2B1B0E, 0xFF7A5230, 0xFF4A2F19};
    private static final String[] DIRECTIONS = {"north", "east", "south", "west"};
    private static final int MASK_Z = 100;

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
        boolean large = minecraft.screen == null && ClientSetup.ENLARGE.isDown();
        List<Component> lines = lines(player);
        int size = large ? Math.min(graphics.guiWidth(), graphics.guiHeight() - 50 - lines.size() * 10) - 6 : Config.MINIMAP_SIZE.get();
        size &= ~1;
        int half = size / 2;
        Config.Corner corner = Config.MINIMAP_CORNER.get();
        boolean leftSide = corner == Config.Corner.TOP_LEFT || corner == Config.Corner.BOTTOM_LEFT;
        boolean topSide = corner == Config.Corner.TOP_LEFT || corner == Config.Corner.TOP_RIGHT;
        int x = leftSide ? MARGIN + Config.MINIMAP_X.get() : graphics.guiWidth() - size - MARGIN - Config.MINIMAP_X.get();
        int y = topSide ? MARGIN + Config.MINIMAP_Y.get() : graphics.guiHeight() - size - lines.size() * 10 - (lines.isEmpty() ? 0 : 4) - MARGIN - Config.MINIMAP_Y.get();
        // Effect icons keep the top right corner to themselves.
        if (corner == Config.Corner.TOP_RIGHT && !player.getActiveEffects().isEmpty()) {
            boolean harmful = player.getActiveEffects().stream().anyMatch(e -> !e.getEffect().value().isBeneficial());
            y += harmful ? 52 : 26;
        }
        if (large) {
            x = (graphics.guiWidth() - size) / 2;
            y = 10;
        }
        x = Mth.clamp(x, 0, Math.max(0, graphics.guiWidth() - size));
        y = Mth.clamp(y, 0, Math.max(0, graphics.guiHeight() - size));

        int zoom = MapPainter.clampZoom(Config.MINIMAP_ZOOM.get());
        float partial = delta.getGameTimeDeltaPartialTick(false);
        double px = Mth.lerp(partial, player.xo, player.getX());
        double pz = Mth.lerp(partial, player.zo, player.getZ());
        boolean round = Config.MINIMAP_SHAPE.get() == Config.Shape.CIRCLE;
        boolean turning = Config.MINIMAP_ROTATE.get();
        float yaw = player.getViewYRot(partial);
        float angle = turning ? 180 - yaw : 0;
        int cx = x + half;
        int cy = y + half;
        ResourceLocation dim = ClientMaps.layer(player);
        double scale = MapPainter.pixelsPerBlock(zoom) / MapPainter.guiScale();

        if (round) disc(graphics, cx, cy, half);
        else MapPainter.frame(graphics, x, y, size, size);
        graphics.flush();
        graphics.enableScissor(x, y, x + size, y + size);
        if (round) mask(graphics, cx, cy, half);
        MapPainter.paper(graphics, x, y, size, size);
        graphics.pose().pushPose();
        graphics.pose().translate(cx, cy, 0);
        if (turning) graphics.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        // The corners of a turned window look farther out.
        int reach = turning && !round ? Mth.ceil(half * Mth.SQRT_OF_TWO) : half;
        MapPainter.paint(graphics, survey, dim, -reach, -reach, reach * 2, reach * 2, px, pz, zoom);
        graphics.drawManaged(() -> Overlays.draw(graphics, dim, px, pz, scale, reach, reach, true));
        graphics.pose().popPose();
        if (round) unmask(graphics, cx, cy, half);
        graphics.disableScissor();

        double cos = Math.cos(Math.toRadians(angle));
        double sin = Math.sin(Math.toRadians(angle));
        Radar.Projection inside = (bx, bz) -> {
            double[] at = {((bx - px) * cos - (bz - pz) * sin) * scale, ((bx - px) * sin + (bz - pz) * cos) * scale};
            if (outside(at, half - 5, round) > 1) return null;
            at[0] += cx;
            at[1] += cy;
            return at;
        };
        Radar.draw(graphics, player, partial, Config.MINIMAP_MOB_SIZE.get(), inside);
        Radar.drawParty(graphics, player, dim, Config.MINIMAP_MOB_SIZE.get(), inside);
        int icons = Config.MINIMAP_ICON_SIZE.get();
        for (Place place : Places.current) {
            if (!place.dim().equals(player.level().dimension().location())) continue;
            double bx = place.x() + 0.5 - px;
            double bz = place.z() + 0.5 - pz;
            double[] at = {(bx * cos - bz * sin) * scale, (bx * sin + bz * cos) * scale};
            double over = outside(at, half - 1 - (int) Math.ceil(Icons.extent(place.style(), icons) / 2), round);
            // What shines in the world waits at the edge.
            if (over > 1 && !place.beacon()) continue;
            if (over > 1) {
                at[0] /= over;
                at[1] /= over;
            }
            Icons.pin(graphics, cx + at[0], cy + at[1], place.style(), icons);
            if (large && place.named() && over <= 1) AtlasScreen.name(graphics, place, cx + at[0], cy + at[1], icons);
        }
        Icons.player(graphics, cx, cy, turning ? 180 : yaw);
        if (Config.MINIMAP_DIRECTIONS.get()) directions(graphics, cx, cy, half, round, angle);
        int ty = y + size + 5;
        for (Component line : lines) {
            int width = minecraft.font.width(line);
            int middle = Mth.clamp(cx, width / 2 + 3, Math.max(width / 2 + 3, graphics.guiWidth() - width / 2 - 3));
            graphics.drawCenteredString(minecraft.font, line, middle, ty, 0xFFFFFFFF);
            ty += 10;
        }
    }

    /** How many times farther out than the edge a point is. */
    private static double outside(double[] at, int half, boolean round) {
        return round ? Math.hypot(at[0], at[1]) / half : Math.max(Math.abs(at[0]), Math.abs(at[1])) / half;
    }

    private static List<Component> lines(LocalPlayer player) {
        List<Component> lines = new ArrayList<>();
        if (Config.MINIMAP_COORDINATES.get()) lines.add(Component.literal(player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ()));
        if (Config.MINIMAP_BIOME.get()) {
            player.level().getBiome(player.blockPosition()).unwrapKey().ifPresent(key -> lines.add(Component.translatable(key.location().toLanguageKey("biome"))));
        }
        if (Config.MINIMAP_TIME.get()) {
            long time = (player.level().getDayTime() + 6000) % 24000;
            lines.add(Component.literal(String.format("%02d:%02d", time / 1000, time % 1000 * 60 / 1000)));
        }
        return lines;
    }

    private static void directions(GuiGraphics graphics, int cx, int cy, int half, boolean round, float angle) {
        var font = Minecraft.getInstance().font;
        for (int i = 0; i < 4; i++) {
            double turn = Math.toRadians(angle + i * 90);
            double[] at = {Math.sin(turn), -Math.cos(turn)};
            double over = outside(at, 1, round);
            Component letter = Component.translatable("direction.boundless_atlas." + DIRECTIONS[i]);
            graphics.pose().pushPose();
            graphics.pose().translate(cx + (int) Math.round(at[0] / over * half) - font.width(letter) / 2, cy + (int) Math.round(at[1] / over * half) - 4, 12);
            graphics.drawString(font, letter, 0, 0, i == 0 ? 0xFFFF6A5A : 0xFFFFFFFF, true);
            graphics.pose().popPose();
        }
    }

    /** Half the width of a circle's row, in whole units so that its edge is made of the same squares as the rest. */
    private static int row(int radius, int y) {
        double dy = y + 0.5;
        return (int) Math.round(Math.sqrt(Math.max(0, radius * radius - dy * dy)));
    }

    private static void disc(GuiGraphics graphics, int cx, int cy, int half) {
        graphics.drawManaged(() -> {
            for (int ring = 0; ring < FRAME.length; ring++) {
                int radius = half + FRAME.length - ring;
                for (int y = -radius; y < radius; y++) graphics.fill(cx - row(radius, y), cy + y, cx + row(radius, y), cy + y + 1, FRAME[ring]);
            }
        });
    }

    /** Lets nothing through outside the circle, by pretending something nearer was drawn there. */
    private static void mask(GuiGraphics graphics, int cx, int cy, int half) {
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        Matrix4f pose = graphics.pose().last().pose();
        quad(buffer, pose, cx - half, cy - half, cx + half, cy + half, -1);
        for (int y = -half; y < half; y++) {
            int row = row(half, y);
            quad(buffer, pose, cx - half, cy + y, cx - row, cy + y + 1, MASK_Z);
            quad(buffer, pose, cx + row, cy + y, cx + half, cy + y + 1, MASK_Z);
        }
        depthOnly(buffer);
        RenderSystem.enableDepthTest();
        MapPainter.masked = true;
    }

    private static void unmask(GuiGraphics graphics, int cx, int cy, int half) {
        MapPainter.masked = false;
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        quad(buffer, graphics.pose().last().pose(), cx - half, cy - half, cx + half, cy + half, -1);
        depthOnly(buffer);
    }

    private static void quad(BufferBuilder buffer, Matrix4f pose, int x0, int y0, int x1, int y1, int z) {
        buffer.addVertex(pose, x0, y0, z);
        buffer.addVertex(pose, x0, y1, z);
        buffer.addVertex(pose, x1, y1, z);
        buffer.addVertex(pose, x1, y0, z);
    }

    private static void depthOnly(BufferBuilder buffer) {
        RenderSystem.setShader(GameRenderer::getPositionShader);
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.colorMask(true, true, true, true);
    }
}
