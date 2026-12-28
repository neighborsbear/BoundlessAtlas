package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import bear.boundlessatlas.survey.Geo;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;

/** Draws maps at any zoom. Every step shows whole pixels, so nothing is ever smoothed. */
public final class MapPainter {
    /** Real screen pixels per block. */
    private static final double[] ZOOMS = {1 / 256d, 1 / 128d, 1 / 64d, 1 / 32d, 1 / 16d, 1 / 8d, 1 / 4d, 1 / 2d, 1, 2, 3, 4, 6, 8};
    static final int ZOOM_COUNT = ZOOMS.length;
    /** Zoom step at which one block is one pixel. */
    static final int NATURAL = 8;
    /** Further out than this, one drawing would stand for too much land. */
    private static final int FIRST_DRAWN_ZOOM = 6;
    private static final ResourceLocation PAPER = ResourceLocation.withDefaultNamespace("textures/map/map_background.png");
    private static final boolean BORROW_ART = ModList.get().isLoaded("antiqueatlas");

    /** While set, what is drawn keeps to the depth that was laid down as a stencil. */
    static boolean masked;

    private MapPainter() {
    }

    static double pixelsPerBlock(int zoom) {
        return ZOOMS[zoom];
    }

    static int clampZoom(int zoom) {
        return Mth.clamp(zoom, 0, ZOOM_COUNT - 1);
    }

    static double guiScale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    /**
     * @param left  distance of the window's left edge from block 0, in pixels of this zoom
     * @param grain least size of a hand-drawn dot, in pixels of this zoom
     */
    static void paint(Quads quads, UUID survey, ResourceLocation dim, double left, double top, int zoom, double grain) {
        if (Config.STYLE.get() == Config.Style.DRAWN && zoom >= FIRST_DRAWN_ZOOM) {
            if (BORROW_ART) DrawnStyle.paint(quads, survey, dim, left, top, ZOOMS[zoom], grain);
            else InkStyle.paint(quads, survey, dim, left, top, ZOOMS[zoom], grain);
            return;
        }
        int level = Math.max(0, NATURAL - zoom);
        int size = Geo.TILE * (int) Math.max(1, ZOOMS[zoom]);
        int x1 = Mth.floor((left + quads.width) / size);
        int z1 = Mth.floor((top + quads.height) / size);
        for (int z = Mth.floor(top / size); z <= z1; z++) {
            for (int x = Mth.floor(left / size); x <= x1; x++) {
                ResourceLocation texture = TileCache.picture(survey, dim, level, x, z);
                if (texture == null) continue;
                quads.begin(texture);
                float px = (float) ((double) x * size - left);
                float py = (float) ((double) z * size - top);
                quads.clipped(px, py, px + size, py + size, 0, 0, 1, 1);
                quads.end();
            }
        }
    }

    /** Fills a window, given in GUI units, with the map around a point. */
    static void paint(GuiGraphics graphics, UUID survey, ResourceLocation dim, int x, int y, int width, int height, double centerX, double centerZ, int zoom) {
        double scale = guiScale();
        int w = (int) (width * scale);
        int h = (int) (height * scale);
        double left = Math.round(centerX * ZOOMS[zoom]) - w / 2;
        double top = Math.round(centerZ * ZOOMS[zoom]) - h / 2;
        paintAt(graphics, survey, dim, x, y, width, height, left, top, zoom);
    }

    /** Like the other one, with the window's corner given in pixels of this zoom. */
    static void paintAt(GuiGraphics graphics, UUID survey, ResourceLocation dim, int x, int y, int width, int height, double left, double top, int zoom) {
        double scale = guiScale();
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale((float) (1 / scale), (float) (1 / scale), 1);
        paint(new Screen(graphics.pose().last().pose(), (int) (width * scale), (int) (height * scale)), survey, dim, left, top, zoom, scale * 0.75);
        graphics.pose().popPose();
    }

    static void paper(GuiGraphics graphics, int x, int y, int width, int height) {
        // The edge of the vanilla map background is a border; its middle repeats well enough.
        int tile = 48;
        graphics.enableScissor(x, y, x + width, y + height);
        if (masked) RenderSystem.enableDepthTest();
        for (int py = 0; py < height; py += tile) {
            for (int px = 0; px < width; px += tile) graphics.blit(PAPER, x + px, y + py, tile, tile, 8, 8, tile, tile, 64, 64);
        }
        graphics.disableScissor();
    }

    static void frame(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.renderOutline(x - 3, y - 3, width + 6, height + 6, 0xFF2B1B0E);
        graphics.renderOutline(x - 2, y - 2, width + 4, height + 4, 0xFF7A5230);
        graphics.renderOutline(x - 1, y - 1, width + 2, height + 2, 0xFF4A2F19);
    }

    private static final class Screen extends Quads {
        private final Matrix4f matrix;
        private BufferBuilder buffer;

        Screen(Matrix4f matrix, float width, float height) {
            super(width, height);
            this.matrix = matrix;
        }

        @Override
        void begin(ResourceLocation texture) {
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            if (masked) RenderSystem.enableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        }

        @Override
        void add(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
            buffer.addVertex(matrix, x0, y0, 0).setUv(u0, v0);
            buffer.addVertex(matrix, x0, y1, 0).setUv(u0, v1);
            buffer.addVertex(matrix, x1, y1, 0).setUv(u1, v1);
            buffer.addVertex(matrix, x1, y0, 0).setUv(u1, v0);
        }

        @Override
        void end() {
            MeshData mesh = buffer.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
            RenderSystem.disableBlend();
        }
    }
}
