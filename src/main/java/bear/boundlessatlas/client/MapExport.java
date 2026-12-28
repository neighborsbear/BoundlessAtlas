package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.survey.Geo;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Saves a whole map as one picture, fetching its tiles a few at a time. */
final class MapExport {
    private static final int LARGEST = 6144;
    private static final int AT_ONCE = 16;
    @Nullable
    private static MapExport running;

    private final UUID survey;
    private final ResourceLocation dim;
    private final int level;
    private final int left;
    private final int top;
    private final NativeImage image;
    private final Deque<int[]> tiles = new ArrayDeque<>();

    private MapExport(UUID survey, Net.DimEntry entry) {
        this.survey = survey;
        dim = entry.dim();
        int width = entry.bounds().width() * 16;
        int height = entry.bounds().height() * 16;
        int shift = 0;
        while (shift < Geo.MAX_LEVEL && Math.max(width, height) >> shift > LARGEST) shift++;
        level = shift;
        left = entry.bounds().minX() * 16 >> level;
        top = entry.bounds().minZ() * 16 >> level;
        image = new NativeImage(Math.clamp(width >> level, 1, LARGEST), Math.clamp(height >> level, 1, LARGEST), true);
        for (int z = Math.floorDiv(top, Geo.TILE); z * Geo.TILE < top + image.getHeight(); z++) {
            for (int x = Math.floorDiv(left, Geo.TILE); x * Geo.TILE < left + image.getWidth(); x++) tiles.add(new int[]{x, z});
        }
    }

    static void start(UUID survey, Net.DimEntry entry) {
        if (running != null) return;
        running = new MapExport(survey, entry);
        say(Component.translatable("message.boundless_atlas.export_started"));
    }

    static void stop() {
        if (running != null) running.image.close();
        running = null;
    }

    static void tick() {
        if (running != null && running.step()) running = null;
    }

    /** True once everything is on its way to the disk. */
    private boolean step() {
        for (int i = Math.min(AT_ONCE, tiles.size()); i > 0; i--) {
            int[] tile = tiles.poll();
            if (!TileCache.ready(survey, dim, level, tile[0], tile[1])) {
                tiles.add(tile);
                continue;
            }
            NativeImage pixels = TileCache.pixels(survey, dim, level, tile[0], tile[1]);
            if (pixels == null) continue;
            int x0 = tile[0] * Geo.TILE - left;
            int y0 = tile[1] * Geo.TILE - top;
            for (int y = Math.max(0, -y0); y < Geo.TILE && y0 + y < image.getHeight(); y++) {
                for (int x = Math.max(0, -x0); x < Geo.TILE && x0 + x < image.getWidth(); x++) image.setPixelRGBA(x0 + x, y0 + y, pixels.getPixelRGBA(x, y));
            }
        }
        if (!tiles.isEmpty()) return false;
        File folder = new File(Minecraft.getInstance().gameDirectory, "screenshots");
        File file = new File(folder, "map_" + dim.getPath().replace('/', '_') + "_" + Util.getFilenameFormattedDateTime() + ".png");
        Util.ioPool().execute(() -> {
            try (image) {
                folder.mkdirs();
                image.writeToFile(file);
                Component link = Component.literal(file.getName()).withStyle(ChatFormatting.UNDERLINE)
                        .withStyle(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, file.getAbsolutePath())));
                Minecraft.getInstance().execute(() -> say(Component.translatable("message.boundless_atlas.exported", link)));
            } catch (IOException e) {
                BoundlessAtlas.LOGGER.error("Could not save the map", e);
                Minecraft.getInstance().execute(() -> say(Component.translatable("message.boundless_atlas.export_failed")));
            }
        });
        return true;
    }

    private static void say(Component text) {
        Minecraft.getInstance().gui.getChat().addMessage(text);
    }
}
