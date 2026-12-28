package bear.boundlessatlas.client;

import bear.boundlessatlas.net.TileWire;
import bear.boundlessatlas.survey.Geo;
import bear.boundlessatlas.survey.Kinds;
import hunternif.mc.impl.atlas.client.SubTile;
import hunternif.mc.impl.atlas.client.SubTileQuartet;
import hunternif.mc.impl.atlas.client.TileRenderIterator;
import hunternif.mc.impl.atlas.client.TileTextureMap;
import hunternif.mc.impl.atlas.core.ITileStorage;
import hunternif.mc.impl.atlas.util.Rect;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import org.jetbrains.annotations.Nullable;

/**
 * Draws our maps with the pictures of an installed Antique Atlas. Only loaded if that mod is there; its art is never
 * part of this mod.
 */
final class DrawnStyle {
    /** Texture pixels in half a drawing, and the size of the texture holding all its shapes. */
    private static final int HALF = 8;
    private static final float TEXTURE_WIDTH = 32;
    private static final float TEXTURE_HEIGHT = 48;
    private static final String[] HEIGHTS = {"_valley", "_low", "_mid", "_high", "_peak"};

    private DrawnStyle() {
    }

    static void paint(Quads quads, UUID survey, ResourceLocation dim, double left, double top, double pixelsPerBlock, double grain) {
        int step = 1;
        while (pixelsPerBlock * step < Math.max(1, grain)) step *= 2;
        double chunk = 16 * pixelsPerBlock;
        int startX = Math.floorDiv(Mth.floor(left / chunk), step) * step - step;
        int startZ = Math.floorDiv(Mth.floor(top / chunk), step) * step - step;
        int endX = Mth.floor((left + quads.width) / chunk) + step;
        int endZ = Mth.floor((top + quads.height) / chunk) + step;
        Rect scope = new Rect(startX, startZ, endX, endZ);
        TileRenderIterator tiles = new TileRenderIterator(new Source(survey, dim, step, scope));
        tiles.setStep(step);
        tiles.setScope(scope);
        // Per texture: x, y, u and v of each quarter tile.
        Map<ResourceLocation, IntArrayList> batches = new LinkedHashMap<>();
        while (tiles.hasNext()) {
            SubTileQuartet quartet = tiles.next();
            for (int i = 0; i < 4; i++) {
                SubTile tile = quartet.get(i);
                if (tile == null || tile.tile == null) continue;
                IntArrayList data = batches.computeIfAbsent(TileTextureMap.instance().getTexture(tile).getTexture(), t -> new IntArrayList());
                data.add(tile.x);
                data.add(tile.y);
                data.add(tile.getTextureU());
                data.add(tile.getTextureV());
            }
        }
        float half = (float) (HALF * pixelsPerBlock * step);
        float originX = (float) (startX * chunk - left);
        float originZ = (float) (startZ * chunk - top);
        batches.forEach((texture, data) -> {
            quads.begin(texture);
            for (int i = 0; i < data.size(); i += 4) {
                float x = originX + data.getInt(i) * half;
                float y = originZ + data.getInt(i + 1) * half;
                float u = data.getInt(i + 2) * HALF;
                float v = data.getInt(i + 3) * HALF;
                quads.clipped(x, y, x + half, y + half, u / TEXTURE_WIDTH, v / TEXTURE_HEIGHT, (u + HALF) / TEXTURE_WIDTH, (v + HALF) / TEXTURE_HEIGHT);
            }
            quads.end();
        });
    }

    /** Stands in for Antique Atlas's own records, so its tiling rules work on our map. */
    private static final class Source implements ITileStorage {
        private final UUID survey;
        private final ResourceLocation dim;
        private final int step;
        private final Rect scope;
        private final Long2ObjectOpenHashMap<TileWire.Kinds> regions = new Long2ObjectOpenHashMap<>();

        Source(UUID survey, ResourceLocation dim, int step, Rect scope) {
            this.survey = survey;
            this.dim = dim;
            this.step = step;
            this.scope = scope;
        }

        @Nullable
        @Override
        public ResourceLocation getTile(int x, int z) {
            for (int i = 0; i < step * step; i++) {
                ResourceLocation tile = chunk(x + i % step, z + i / step);
                if (tile != null) return tile;
            }
            return null;
        }

        @Nullable
        private ResourceLocation chunk(int cx, int cz) {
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
            return switch (kind) {
                case Kinds.EMPTY -> null;
                case Kinds.WATER -> biome(Biomes.RIVER.location(), -1);
                case Kinds.ICE -> biome(Biomes.FROZEN_RIVER.location(), -1);
                case Kinds.SWAMP_WATER, Kinds.RAVINE, Kinds.LAVA, Kinds.LAVA_SHORE, Kinds.END_VOID ->
                        ResourceLocation.fromNamespaceAndPath("antiqueatlas", kind.substring(1));
                default -> {
                    ResourceLocation id = ResourceLocation.tryParse(kind);
                    yield id == null ? null : biome(id, region.elevations()[i]);
                }
            };
        }

        /** Antique Atlas has a picture per biome and height; it picks them the first time a biome is seen. */
        private static ResourceLocation biome(ResourceLocation id, int elevation) {
            TileTextureMap pictures = TileTextureMap.instance();
            if (!pictures.isRegistered(id)) {
                ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, id);
                var level = Minecraft.getInstance().level;
                boolean known = level != null && level.registryAccess().registryOrThrow(Registries.BIOME).containsKey(key);
                pictures.autoRegister(id, known ? key : Biomes.PLAINS);
            }
            if (elevation < 0 || elevation >= HEIGHTS.length) return id;
            ResourceLocation raised = id.withSuffix(HEIGHTS[elevation]);
            return pictures.isRegistered(raised) ? raised : id;
        }

        @Override
        public boolean hasTileAt(int x, int z) {
            return getTile(x, z) != null;
        }

        @Override
        public Rect getScope() {
            return scope;
        }

        @Override
        public void setTile(int x, int z, ResourceLocation tile) {
        }

        @Override
        public ResourceLocation removeTile(int x, int z) {
            return null;
        }
    }
}
