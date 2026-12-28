package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import com.mojang.blaze3d.platform.NativeImage;
import hudcompassfaces.client.MobIcons;
import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Mob faces made by Hud Compass Mob Faces, enlarged by whole numbers for the map. That mod keeps one size of each for
 * the compass, so the map makes its own from the same pixels.
 */
final class MobHeads {
    private static final int KEPT = 256;
    private static final int BORDER = 0xFF000000;
    private static final Map<Key, Head> HEADS = new LinkedHashMap<>(64, 0.75f, true);
    @Nullable
    private static final Field PIXELS = field("pixels");
    @Nullable
    private static final Field DENSITY = field("density");
    private static int nextId;

    /** The minimap and a map may want the same face at different sizes in one frame. */
    private record Key(MobIcons.Icon icon, int room) {
    }

    /** Width and height in screen pixels. */
    record Head(ResourceLocation texture, int width, int height) {
    }

    private MobHeads() {
    }

    @Nullable
    private static Field field(String name) {
        try {
            Field field = MobIcons.Icon.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException e) {
            BoundlessAtlas.LOGGER.warn("This version of Hud Compass Mob Faces keeps its icons differently, so maps show dots", e);
            return null;
        }
    }

    /** @param room screen pixels the longer side should roughly take */
    @Nullable
    static Head of(LivingEntity mob, int room) {
        if (PIXELS == null || DENSITY == null) return null;
        MobIcons.Icon icon = MobIcons.get(mob);
        if (icon == null) return null;
        Key key = new Key(icon, room);
        Head head = HEADS.get(key);
        if (head != null) return head;
        try {
            head = make((NativeImage) PIXELS.get(icon), DENSITY.getInt(icon), room);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        HEADS.put(key, head);
        if (HEADS.size() > KEPT) {
            Iterator<Head> it = HEADS.values().iterator();
            release(it.next());
            it.remove();
        }
        return head;
    }

    private static Head make(NativeImage pixels, int density, int room) {
        int longest = Math.max(pixels.getWidth(), pixels.getHeight());
        // Every pixel of the mob's texture becomes the same whole number of screen pixels.
        int zoom = Math.max(1, Math.round((float) room * density / longest));
        int skip = density;
        while (zoom > 1 && longest * zoom / skip > room * 1.3f) zoom--;
        while (longest * zoom / skip > room * 1.3f) skip++;
        int w = Math.max(1, pixels.getWidth() * zoom / skip);
        int h = Math.max(1, pixels.getHeight() * zoom / skip);
        NativeImage image = new NativeImage(w + 2, h + 2, true);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int color = pixels.getPixelRGBA(Math.min((2 * x + 1) * skip / (2 * zoom), pixels.getWidth() - 1), Math.min((2 * y + 1) * skip / (2 * zoom), pixels.getHeight() - 1));
                if (color >>> 24 <= 25) continue;
                image.setPixelRGBA(x + 1, y + 1, color);
            }
        }
        boolean[] filled = new boolean[(w + 2) * (h + 2)];
        for (int i = 0; i < filled.length; i++) filled[i] = image.getPixelRGBA(i % (w + 2), i / (w + 2)) != 0;
        for (int i = 0; i < filled.length; i++) {
            int x = i % (w + 2);
            int y = i / (w + 2);
            if (!filled[i] && (x > 0 && filled[i - 1] || x < w + 1 && filled[i + 1] || y > 0 && filled[i - w - 2] || y < h + 1 && filled[i + w + 2])) image.setPixelRGBA(x, y, BORDER);
        }
        ResourceLocation location = BoundlessAtlas.id("head/" + nextId++);
        Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(image));
        return new Head(location, w + 2, h + 2);
    }

    private static void release(Head head) {
        Minecraft.getInstance().getTextureManager().release(head.texture);
    }

    static void clear() {
        HEADS.values().forEach(MobHeads::release);
        HEADS.clear();
    }
}
