package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Marked places in the world itself: a light like a beacon's, with its icon and distance on it. */
final class Beams {
    private static final int TOP = 1024;
    /** Inside of this the light would only be in the way. */
    private static final double TOO_NEAR = 3;
    /** Only the name of the one looked at is written, if it is this near to the middle of the screen. */
    private static final int LOOK = 45;

    private record Label(Place place, float x, float y, int distance) {
    }

    /** Where each stands on the screen this frame. Drawn with the HUD, so that the text keeps to whole pixels. */
    private static final List<Label> LABELS = new ArrayList<>();

    private Beams() {
    }

    static void inWorld(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        LABELS.clear();
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || Config.BEAM_DISTANCE.get() == 0 || minecraft.options.hideGui) return;
        Vec3 camera = event.getCamera().getPosition();
        // Fog swallows what is farther, so distant lights are drawn nearer and thinner.
        double limit = minecraft.options.getEffectiveRenderDistance() * 16 * 0.6;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        Matrix4f projection = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        for (Place place : Places.current) {
            if (!place.beacon() || !place.dim().equals(player.level().dimension().location())) continue;
            double dx = place.x() + 0.5 - camera.x;
            double dz = place.z() + 0.5 - camera.z;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance > Config.BEAM_DISTANCE.get()) continue;
            double nearer = Math.min(1, limit / distance);
            int foot = place.y() == null ? player.level().getMinBuildHeight() : place.y();
            if (distance > TOO_NEAR) {
                float width = (float) Math.max(0.2, distance * nearer * 0.004);
                event.getPoseStack().pushPose();
                event.getPoseStack().translate(dx * nearer - 0.5, foot - camera.y, dz * nearer - 0.5);
                BeaconRenderer.renderBeaconBeam(event.getPoseStack(), buffers, BeaconRenderer.BEAM_LOCATION, partial, 1, player.level().getGameTime(), 0, TOP - foot,
                        0xFF000000 | place.color(), width, width * 1.25f);
                event.getPoseStack().popPose();
            }
            Vector4f at = projection.transform(new Vector4f((float) dx, (float) (height(player, place, camera) - camera.y), (float) dz, 1));
            if (at.w <= 0.05f) continue;
            LABELS.add(new Label(place, at.x / at.w, at.y / at.w, (int) Math.sqrt(player.distanceToSqr(place.x() + 0.5, place.y() == null ? player.getY() : place.y(), place.z() + 0.5))));
        }
        buffers.endBatch();
    }

    /** On the ground there, or level with the eye while that is not known. */
    private static double height(LocalPlayer player, Place place, Vec3 camera) {
        if (place.y() != null) return place.y() + 1.5;
        if (!player.clientLevel.hasChunk(place.x() >> 4, place.z() >> 4) || player.level().dimensionType().hasCeiling()) return camera.y;
        return player.level().getHeight(Heightmap.Types.WORLD_SURFACE, place.x(), place.z()) + 2.5;
    }

    static void onScreen(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (LABELS.isEmpty() || minecraft.options.hideGui || minecraft.screen instanceof AtlasScreen || ClientSetup.ENLARGE.isDown()) return;
        int looked = -1;
        float nearest = LOOK * 2f / graphics.guiWidth();
        for (int i = 0; i < LABELS.size(); i++) {
            if (LABELS.get(i).distance < TOO_NEAR || Math.abs(LABELS.get(i).x) > nearest) continue;
            looked = i;
            nearest = Math.abs(LABELS.get(i).x);
        }
        for (int i = 0; i < LABELS.size(); i++) {
            Label label = LABELS.get(i);
            if (label.distance < TOO_NEAR) continue;
            int x = Math.round((label.x + 1) / 2 * graphics.guiWidth());
            int y = Mth.clamp(Math.round((1 - label.y) / 2 * graphics.guiHeight()), 24, graphics.guiHeight() - 60);
            if (x < -8 || x > graphics.guiWidth() + 8) continue;
            int size = Config.WORLD_ICON_SIZE.get();
            Icons.middle(graphics, x, y, 9, label.place.style(), size);
            if (i != looked) continue;
            Component away = Component.translatable("screen.boundless_atlas.distance", label.distance);
            Component text = label.place.named() ? Component.empty().append(label.place.name()).append("  ").append(away) : away;
            int half = minecraft.font.width(text) / 2;
            int under = y + (int) Math.ceil(Icons.extent(label.place.style(), size) / 2) + 2;
            graphics.fill(x - half - 2, under, x + half + 3, under + 11, 0x80000000);
            graphics.drawString(minecraft.font, text, x - half, under + 2, 0xFFFFFFFF);
        }
    }
}
