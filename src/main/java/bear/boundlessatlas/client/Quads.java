package bear.boundlessatlas.client;

import net.minecraft.resources.ResourceLocation;

/** Takes textured rectangles clipped to a window of the given size. */
abstract class Quads {
    final float width;
    final float height;

    Quads(float width, float height) {
        this.width = width;
        this.height = height;
    }

    abstract void begin(ResourceLocation texture);

    abstract void add(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1);

    abstract void end();

    final void clipped(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
        float left = Math.max(x0, 0);
        float top = Math.max(y0, 0);
        float right = Math.min(x1, width);
        float bottom = Math.min(y1, height);
        if (left >= right || top >= bottom) return;
        float du = (u1 - u0) / (x1 - x0);
        float dv = (v1 - v0) / (y1 - y0);
        add(left, top, right, bottom, u0 + (left - x0) * du, v0 + (top - y0) * dv, u1 - (x1 - right) * du, v1 - (y1 - bottom) * dv);
    }
}
