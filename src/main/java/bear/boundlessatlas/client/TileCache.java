package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.net.TileWire;
import bear.boundlessatlas.survey.Geo;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Map tiles as textures, fetched when first drawn. Render thread only. */
public final class TileCache {
    private static final int SOFT_LIMIT = 96;
    private static final long KEEP_MILLIS = 3_000;
    private static final long RETRY_MILLIS = 10_000;
    private static final Map<Key, Entry> ENTRIES = new HashMap<>();
    private static final Map<UUID, List<Net.TileRef>> WANTED = new HashMap<>();
    private static int nextId;

    private record Key(UUID survey, Net.TileRef tile) {
    }

    private static final class Entry {
        @Nullable
        DynamicTexture texture;
        @Nullable
        ResourceLocation location;
        TileWire.@Nullable Kinds kinds;
        boolean upload;
        boolean stale = true;
        /** 0 when nothing is on its way. */
        long asked;
        long used;
        /** Chunks drawn while a tile was on its way, which it may not contain yet. */
        final List<Net.ChunkEntry> late = new ArrayList<>();

        void release() {
            if (location != null) Minecraft.getInstance().getTextureManager().release(location);
            texture = null;
            location = null;
        }
    }

    private TileCache() {
    }

    private static Entry entry(UUID survey, Net.TileRef tile) {
        Entry entry = ENTRIES.computeIfAbsent(new Key(survey, tile), k -> new Entry());
        long now = System.currentTimeMillis();
        entry.used = now;
        if (entry.stale && entry.asked == 0 || entry.asked != 0 && now - entry.asked > RETRY_MILLIS) {
            entry.asked = now;
            WANTED.computeIfAbsent(survey, s -> new ArrayList<>()).add(tile);
        }
        return entry;
    }

    /** Null while loading, or if nothing is drawn there. */
    @Nullable
    public static ResourceLocation picture(UUID survey, ResourceLocation dim, int level, int x, int z) {
        Entry entry = entry(survey, new Net.TileRef(dim, level, x, z));
        if (entry.upload && entry.texture != null) {
            entry.texture.upload();
            entry.upload = false;
        }
        return entry.location;
    }

    /** Whether the answer for this tile has arrived. Asks for it if not. */
    static boolean ready(UUID survey, ResourceLocation dim, int level, int x, int z) {
        Entry entry = entry(survey, new Net.TileRef(dim, level, x, z));
        return !entry.stale && entry.asked == 0;
    }

    @Nullable
    static NativeImage pixels(UUID survey, ResourceLocation dim, int level, int x, int z) {
        Entry entry = ENTRIES.get(new Key(survey, new Net.TileRef(dim, level, x, z)));
        return entry == null || entry.texture == null ? null : entry.texture.getPixels();
    }

    public static TileWire.@Nullable Kinds kinds(UUID survey, ResourceLocation dim, int x, int z) {
        return entry(survey, new Net.TileRef(dim, Net.KINDS_LEVEL, x, z)).kinds;
    }

    static void tick() {
        WANTED.forEach((survey, tiles) -> {
            for (int i = 0; i < tiles.size(); i += Net.MAX_REQUESTS) {
                PacketDistributor.sendToServer(new Net.RequestTiles(survey, List.copyOf(tiles.subList(i, Math.min(tiles.size(), i + Net.MAX_REQUESTS)))));
            }
        });
        WANTED.clear();
        if (ENTRIES.size() <= SOFT_LIMIT) return;
        long old = System.currentTimeMillis() - KEEP_MILLIS;
        Iterator<Entry> it = ENTRIES.values().iterator();
        while (it.hasNext()) {
            Entry entry = it.next();
            if (entry.used < old && entry.asked == 0) {
                entry.release();
                it.remove();
            }
        }
    }

    static void clear() {
        ENTRIES.values().forEach(Entry::release);
        ENTRIES.clear();
        WANTED.clear();
    }

    static void receive(Net.TileData packet) {
        Entry entry = ENTRIES.get(new Key(packet.survey(), packet.tile()));
        if (entry == null) return;
        entry.asked = 0;
        entry.stale = false;
        try {
            if (packet.tile().level() == Net.KINDS_LEVEL) {
                entry.kinds = packet.data().length == 0 ? null : TileWire.readKinds(packet.data());
            } else if (packet.data().length == 0) {
                entry.release();
            } else {
                byte[] pixels = TileWire.readPicture(packet.data());
                NativeImage image = image(entry);
                for (int i = 0; i < pixels.length; i++) image.setPixelRGBA(i % Geo.TILE, i / Geo.TILE, color(pixels[i]));
                entry.upload = true;
            }
        } catch (IOException e) {
            BoundlessAtlas.LOGGER.error("Received a broken map tile", e);
        }
        for (Net.ChunkEntry chunk : entry.late) draw(entry, packet.tile().level(), chunk);
        entry.late.clear();
    }

    private static NativeImage image(Entry entry) {
        if (entry.texture == null) {
            entry.texture = new DynamicTexture(Geo.TILE, Geo.TILE, true);
            entry.texture.setFilter(false, false);
            entry.location = BoundlessAtlas.id("tile/" + nextId++);
            Minecraft.getInstance().getTextureManager().register(entry.location, entry.texture);
        }
        return entry.texture.getPixels();
    }

    static void receive(Net.ChunksDrawn packet) {
        for (Net.ChunkEntry chunk : packet.chunks()) {
            for (int level = Net.KINDS_LEVEL; level <= Geo.MAX_LEVEL; level++) {
                int shift = Math.max(level, 0);
                Net.TileRef ref = new Net.TileRef(packet.dim(), level, Geo.tileOfChunk(chunk.cx(), shift), Geo.tileOfChunk(chunk.cz(), shift));
                Entry entry = ENTRIES.get(new Key(packet.survey(), ref));
                if (entry == null) continue;
                if (entry.asked != 0) entry.late.add(chunk);
                draw(entry, level, chunk);
            }
        }
    }

    static void redrawn(UUID survey) {
        ENTRIES.forEach((key, entry) -> {
            if (key.survey.equals(survey)) entry.stale = true;
        });
    }

    private static void draw(Entry entry, int level, Net.ChunkEntry chunk) {
        byte[] colors = chunk.shot().colors();
        if (level == Net.KINDS_LEVEL) {
            if (entry.kinds == null) entry.kinds = new TileWire.Kinds(new String[Geo.REGION * Geo.REGION], new byte[Geo.REGION * Geo.REGION]);
            int i = Geo.localIndex(chunk.cx(), chunk.cz());
            entry.kinds.kinds()[i] = chunk.shot().kind();
            entry.kinds.elevations()[i] = chunk.shot().elevation();
            return;
        }
        NativeImage image = image(entry);
        int x0 = Geo.chunkPixel(chunk.cx(), level);
        int z0 = Geo.chunkPixel(chunk.cz(), level);
        if (level > Geo.CHUNK_PIXEL_LEVEL) {
            if (image.getPixelRGBA(x0, z0) == 0) image.setPixelRGBA(x0, z0, color(Geo.sample(colors, 0, 0, Geo.CHUNK_PIXEL_LEVEL)));
        } else {
            int size = 16 >> level;
            for (int z = 0; z < size; z++) {
                for (int x = 0; x < size; x++) image.setPixelRGBA(x0 + x, z0 + z, color(Geo.sample(colors, x, z, level)));
            }
        }
        entry.upload = true;
    }

    /** In the byte order NativeImage uses: alpha, blue, green, red. */
    private static int color(byte packed) {
        if (packed == 0) return 0;
        int abgr = MapColor.getColorFromPackedId(packed & 0xFF);
        if (Config.STYLE.get() != Config.Style.SEPIA) return abgr;
        int light = ((abgr & 0xFF) * 30 + (abgr >> 8 & 0xFF) * 59 + (abgr >> 16 & 0xFF) * 11) / 100;
        // Dark ink at the bottom of the range, parchment at the top, in steps like the map palette's own.
        int step = Math.min(15, light / 14);
        int red = 0x4A + (0xE8 - 0x4A) * step / 15;
        int green = 0x32 + (0xD2 - 0x32) * step / 15;
        int blue = 0x1E + (0xA4 - 0x1E) * step / 15;
        return 0xFF000000 | blue << 16 | green << 8 | red;
    }
}
