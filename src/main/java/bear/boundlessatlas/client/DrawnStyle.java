package bear.boundlessatlas.client;

import bear.boundlessatlas.net.TileWire;
import bear.boundlessatlas.survey.Geo;
import folk.sisby.antique_atlas.TerrainTileProvider;
import folk.sisby.antique_atlas.TileElevation;
import folk.sisby.antique_atlas.TileTexture;
import folk.sisby.antique_atlas.WorldAtlasData;
import folk.sisby.antique_atlas.gui.tiles.SubTile;
import folk.sisby.antique_atlas.gui.tiles.TileRenderIterator;
import folk.sisby.antique_atlas.reloader.BiomeTileProviders;
import folk.sisby.antique_atlas.util.Rect;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

/**
 * Draws our maps with the pictures of an installed Antique Atlas. Only loaded if that mod is there; its art is never
 * part of this mod.
 */
final class DrawnStyle {
    /** Texture pixels in half a drawing, and the size of the texture holding all its shapes. */
    private static final int HALF = 8;
    private static final float TEXTURE_WIDTH = 32;
    private static final float TEXTURE_HEIGHT = 48;
    private static final Map<String, String> FEATURES = Map.of("#empty", "empty", "#end_void", "end_void", "#water", "water", "#swamp_water", "swamp_water",
            "#ice", "ice", "#ravine", "ravine", "#lava", "lava", "#lava_shore", "lava_shore");

    private DrawnStyle() {
    }

    /** False if Antique Atlas is not ready yet. */
    static boolean paint(Quads quads, float width, float height, UUID survey, ResourceLocation dim, double left, double top, double pixelsPerBlock, double grain) {
        BiomeTileProviders providers = BiomeTileProviders.getInstance();
        if (!providers.hasFallbacks()) {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null) return false;
            providers.registerFallbacks(level.registryAccess().registryOrThrow(Registries.BIOME));
        }
        int step = 1;
        while (pixelsPerBlock * step < Math.max(1, grain)) step *= 2;
        double chunk = 16 * pixelsPerBlock;
        int startX = Math.floorDiv(Mth.floor(left / chunk), step) * step - step;
        int startZ = Math.floorDiv(Mth.floor(top / chunk), step) * step - step;
        int endX = Mth.floor((left + width) / chunk) + step;
        int endZ = Mth.floor((top + height) / chunk) + step;
        Collector tiles = new Collector(new Source(survey, dim, step, providers));
        tiles.setStep(step);
        tiles.setScope(new Rect(startX, startZ, endX, endZ));
        float half = (float) (HALF * pixelsPerBlock * step);
        float originX = (float) (startX * chunk - left);
        float originZ = (float) (startZ * chunk - top);
        for (Map.Entry<ResourceLocation, IntArrayList> batch : tiles.collect().entrySet()) {
            IntArrayList data = batch.getValue();
            quads.begin(batch.getKey());
            for (int i = 0; i < data.size(); i += 4) {
                float x = originX + data.getInt(i) * half;
                float y = originZ + data.getInt(i + 1) * half;
                float u = data.getInt(i + 2) * HALF;
                float v = data.getInt(i + 3) * HALF;
                quads.clipped(x, y, x + half, y + half, u / TEXTURE_WIDTH, v / TEXTURE_HEIGHT, (u + HALF) / TEXTURE_WIDTH, (v + HALF) / TEXTURE_HEIGHT);
            }
            quads.end();
        }
        return true;
    }

    /** Reads the quarter tiles straight from the iterator, whose fields are the same in every edition of Antique Atlas. */
    private static final class Collector extends TileRenderIterator {
        Collector(WorldAtlasData tiles) {
            super(tiles);
        }

        /** Per texture: x, y, u and v of each quarter tile. */
        Map<ResourceLocation, IntArrayList> collect() {
            Map<ResourceLocation, IntArrayList> batches = new HashMap<>();
            while (hasNext()) {
                next();
                add(batches, _d);
                add(batches, _e);
                add(batches, _h);
                add(batches, _i);
            }
            return batches;
        }

        private static void add(Map<ResourceLocation, IntArrayList> batches, SubTile tile) {
            if (tile == null || tile.texture == null) return;
            IntArrayList data = batches.computeIfAbsent(tile.texture.id(), t -> new IntArrayList());
            data.add(tile.x);
            data.add(tile.y);
            data.add(tile.getTextureU());
            data.add(tile.getTextureV());
        }
    }

    /** Stands in for Antique Atlas's own records, so its tiling rules work on our map. */
    private static final class Source extends WorldAtlasData {
        private final UUID survey;
        private final ResourceLocation dim;
        private final int step;
        private final BiomeTileProviders providers;
        private final Long2ObjectOpenHashMap<TileWire.Kinds> regions = new Long2ObjectOpenHashMap<>();

        Source(UUID survey, ResourceLocation dim, int step, BiomeTileProviders providers) {
            this.survey = survey;
            this.dim = dim;
            this.step = step;
            this.providers = providers;
        }

        @Override
        public TileTexture getTile(int x, int z) {
            for (int i = 0; i < step * step; i++) {
                TileTexture texture = chunk(x + i % step, z + i / step);
                if (texture != null) return texture;
            }
            return null;
        }

        private TileTexture chunk(int cx, int cz) {
            int rx = cx >> Geo.REGION_SHIFT;
            int rz = cz >> Geo.REGION_SHIFT;
            long key = ChunkPos.asLong(rx, rz);
            TileWire.Kinds region = regions.get(key);
            if (region == null) {
                if (regions.containsKey(key)) return null;
                region = TileCache.kinds(survey, dim, rx, rz);
                regions.put(key, region);
                if (region == null) return null;
            }
            int i = Geo.localIndex(cx, cz);
            String kind = region.kinds()[i];
            if (kind == null) return null;
            String feature = FEATURES.get(kind);
            ResourceLocation id = feature == null ? ResourceLocation.tryParse(kind) : ResourceLocation.fromNamespaceAndPath("antique_atlas", "feature/" + feature);
            if (id == null) return null;
            TerrainTileProvider provider = providers.getTileProvider(id);
            int elevation = region.elevations()[i];
            TileElevation[] elevations = TileElevation.values();
            return provider.getTexture(new ChunkPos(cx, cz), elevation >= 0 && elevation < elevations.length ? elevations[elevation] : null);
        }
    }
}
