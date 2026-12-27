package bear.boundlessatlas.client;

import bear.boundlessatlas.survey.Geo;
import bear.boundlessatlas.survey.SheetInfo;
import bear.boundlessatlas.world.WallMap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class WallMapRenderer extends EntityRenderer<WallMap> {
    private static final ResourceLocation WOOD = ResourceLocation.withDefaultNamespace("textures/block/dark_oak_planks.png");
    private static final ResourceLocation PAPER = ResourceLocation.withDefaultNamespace("textures/map/map_background.png");
    private static final float DEPTH = 0.03125f;
    private static final float FRAME = 0.0625f;
    /** Enough detail to read up close without loading more tiles than a big wall needs. */
    private static final int MAX_PIXELS_PER_BLOCK = 160;

    WallMapRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(WallMap map, float yaw, float partial, PoseStack poses, MultiBufferSource buffers, int light) {
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(-yaw));
        // From here x runs right and y down when looking at the map, and z towards the viewer.
        poses.scale(1, -1, 1);
        float width = map.blocksWide();
        float height = map.blocksHigh();
        frame(poses, buffers.getBuffer(RenderType.entitySolid(WOOD)), width, height, light);
        SheetInfo sheet = map.sheet();
        if (sheet != null) picture(sheet, poses, buffers, width - FRAME * 2, height - FRAME * 2, light);
        poses.popPose();
        super.render(map, yaw, partial, poses, buffers, light);
    }

    private static void frame(PoseStack poses, VertexConsumer buffer, float width, float height, int light) {
        PoseStack.Pose pose = poses.last();
        float x = width / 2;
        float y = height / 2;
        float z = DEPTH;
        quad(pose, buffer, light, 0, 0, 1, new float[][]{{-x, -y, z}, {-x, y, z}, {x, y, z}, {x, -y, z}}, width, height);
        quad(pose, buffer, light, 0, 0, -1, new float[][]{{x, -y, -z}, {x, y, -z}, {-x, y, -z}, {-x, -y, -z}}, width, height);
        quad(pose, buffer, light, 0, -1, 0, new float[][]{{-x, -y, -z}, {-x, -y, z}, {x, -y, z}, {x, -y, -z}}, width, FRAME);
        quad(pose, buffer, light, 0, 1, 0, new float[][]{{-x, y, z}, {-x, y, -z}, {x, y, -z}, {x, y, z}}, width, FRAME);
        quad(pose, buffer, light, -1, 0, 0, new float[][]{{-x, -y, -z}, {-x, y, -z}, {-x, y, z}, {-x, -y, z}}, FRAME, height);
        quad(pose, buffer, light, 1, 0, 0, new float[][]{{x, -y, z}, {x, y, z}, {x, y, -z}, {x, -y, -z}}, FRAME, height);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int light, float nx, float ny, float nz, float[][] corners, float u, float v) {
        for (int i = 0; i < 4; i++) {
            float[] c = corners[i];
            buffer.addVertex(pose, c[0], c[1], c[2]).setColor(-1).setUv(i > 1 ? u : 0, i == 1 || i == 2 ? v : 0)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        }
    }

    private static void picture(SheetInfo sheet, PoseStack poses, MultiBufferSource buffers, float width, float height, int light) {
        double landWidth = sheet.rect().width() * 16d;
        double landHeight = sheet.rect().height() * 16d;
        double perBlock = Math.max(landWidth / width, landHeight / height);
        int level = 0;
        while (level < Geo.MAX_LEVEL && perBlock > MAX_PIXELS_PER_BLOCK) {
            level++;
            perBlock /= 2;
        }
        int zoom = MapPainter.NATURAL - level;
        double pixels = MapPainter.pixelsPerBlock(zoom);
        float w = (float) (width * perBlock);
        float h = (float) (height * perBlock);
        poses.pushPose();
        poses.translate(-width / 2, -height / 2, DEPTH + 0.002f);
        poses.scale(width / w, height / h, 1);
        Wall quads = new Wall(poses, buffers, w, h, light);
        quads.begin(PAPER);
        quads.clipped(0, 0, w, h, 0.125f, 0.125f, 0.875f, 0.875f);
        poses.translate(0, 0, 0.002f);
        MapPainter.paint(quads, sheet.survey(), sheet.dim(), sheet.rect().minX() * 16d * pixels - (w - landWidth * pixels) / 2,
                sheet.rect().minZ() * 16d * pixels - (h - landHeight * pixels) / 2, zoom, perBlock / 96);
        poses.popPose();
    }

    private static final class Wall extends Quads {
        private final PoseStack poses;
        private final MultiBufferSource buffers;
        private final int light;
        private VertexConsumer buffer;

        Wall(PoseStack poses, MultiBufferSource buffers, float width, float height, int light) {
            super(width, height);
            this.poses = poses;
            this.buffers = buffers;
            this.light = light;
        }

        @Override
        void begin(ResourceLocation texture) {
            buffer = buffers.getBuffer(RenderType.text(texture));
        }

        @Override
        void add(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
            PoseStack.Pose pose = poses.last();
            buffer.addVertex(pose, x0, y0, 0).setColor(-1).setUv(u0, v0).setLight(light);
            buffer.addVertex(pose, x0, y1, 0).setColor(-1).setUv(u0, v1).setLight(light);
            buffer.addVertex(pose, x1, y1, 0).setColor(-1).setUv(u1, v1).setLight(light);
            buffer.addVertex(pose, x1, y0, 0).setColor(-1).setUv(u1, v0).setLight(light);
        }

        @Override
        void end() {
        }
    }

    @Override
    public ResourceLocation getTextureLocation(WallMap map) {
        return WOOD;
    }
}
