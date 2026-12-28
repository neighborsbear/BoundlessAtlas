package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.net.TileWire;
import bear.boundlessatlas.survey.Geo;
import bear.boundlessatlas.survey.Kinds;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/** Draws maps with this mod's own ink pictures, one per chunk. The pictures come from tools/draw_ink.py. */
final class InkStyle {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(BoundlessAtlas.ID, "textures/gui/ink.png");
    private static final float SHEET = 256;
    private static final int CELL = 16;
    private static final int HALF = 8;
    private static final int AREAS_TOP = 128;
    private static final int AREA_WIDTH = 48;

    /** Pictures in the order they have on the texture: first the drawings, then the areas with a shore. */
    private enum Look {
        PLAINS, FLOWERS, FOREST, BIRCH, DARK, CONIFER, SNOW_FOREST, JUNGLE, SAVANNA, DESERT, BADLANDS, SNOW, SWAMP, BEACH, MUSHROOM, CHERRY, MOUNTAIN,
        SNOW_MOUNTAIN, WOOD_MOUNTAIN, HILLS, WOOD_HILLS, NETHER, FUNGI, BASALT, END, CHORUS, RAVINE,
        WATER, SWAMP_WATER, ICE, LAVA, VOID;

        boolean area() {
            return ordinal() >= WATER.ordinal();
        }

        /** What this land looks like that far above the sea. */
        Look raised(int elevation) {
            if (elevation < 3) return this;
            boolean peak = elevation > 3;
            return switch (this) {
                case PLAINS, FLOWERS, SAVANNA -> peak ? MOUNTAIN : HILLS;
                case FOREST, BIRCH, DARK, CONIFER, JUNGLE, CHERRY -> peak ? WOOD_MOUNTAIN : WOOD_HILLS;
                case SNOW, SNOW_FOREST -> peak ? SNOW_MOUNTAIN : this;
                default -> this;
            };
        }
    }

    private static final Map<String, Look> BY_KIND = new HashMap<>();
    @Nullable
    private static ClientLevel level;

    private InkStyle() {
    }

    static void paint(Quads quads, UUID survey, ResourceLocation dim, double left, double top, double pixelsPerBlock, double grain) {
        int step = 1;
        while (pixelsPerBlock * step < Math.max(1, grain)) step *= 2;
        double cell = CELL * pixelsPerBlock * step;
        int minX = Mth.floor(left / cell);
        int minZ = Mth.floor(top / cell);
        int width = Mth.floor((left + quads.width) / cell) - minX + 1;
        int height = Mth.floor((top + quads.height) / cell) - minZ + 1;
        // One more on every side, since shores depend on what lies next to them.
        Look[] looks = new Look[(width + 2) * (height + 2)];
        Source source = new Source(survey, dim);
        for (int z = 0; z < height + 2; z++) {
            for (int x = 0; x < width + 2; x++) looks[z * (width + 2) + x] = source.look(minX + x - 1, minZ + z - 1, step);
        }
        float dot = (float) (pixelsPerBlock * step);
        quads.begin(TEXTURE);
        for (int z = 1; z <= height; z++) {
            for (int x = 1; x <= width; x++) {
                int i = z * (width + 2) + x;
                Look look = looks[i];
                if (look == null) continue;
                int worldX = minX + x - 1;
                int worldZ = minZ + z - 1;
                float px = (float) (worldX * cell - left);
                float py = (float) (worldZ * cell - top);
                int seed = (int) (Mth.getSeed(worldX, 0, worldZ) >>> 16);
                if (look.area()) {
                    for (int corner = 0; corner < 4; corner++) {
                        int dx = (corner & 1) == 0 ? -1 : 1;
                        int dz = (corner & 2) == 0 ? -(width + 2) : width + 2;
                        int shape = shape(joins(look, looks[i + dx]), joins(look, looks[i + dz]), joins(look, looks[i + dx + dz]), seed >> corner * 2 & 3);
                        int u = (look.ordinal() - Look.WATER.ordinal()) * AREA_WIDTH + shape * HALF;
                        draw(quads, px + (corner & 1) * HALF * dot, py + (corner >> 1) * HALF * dot, dot, u, AREAS_TOP + corner * HALF, HALF);
                    }
                } else {
                    int n = look.ordinal();
                    draw(quads, px, py, dot, (n % 4 * 4 + (seed & 3)) * CELL, n / 4 * CELL, CELL);
                }
            }
        }
        quads.end();
    }

    private static void draw(Quads quads, float x, float y, float dot, int u, int v, int size) {
        quads.clipped(x, y, x + size * dot, y + size * dot, u / SHEET, v / SHEET, (u + size) / SHEET, (v + size) / SHEET);
    }

    /** No shore is drawn towards land nobody has seen yet. */
    private static boolean joins(Look look, @Nullable Look other) {
        return other == null || other == look || (look == Look.WATER || look == Look.SWAMP_WATER || look == Look.ICE)
                && (other == Look.WATER || other == Look.SWAMP_WATER || other == Look.ICE);
    }

    private static int shape(boolean beside, boolean above, boolean across, int roll) {
        if (beside && above) return across ? roll == 0 ? 1 : 0 : 5;
        if (beside) return 2;
        return above ? 3 : 4;
    }

    private static final class Source {
        private final UUID survey;
        private final ResourceLocation dim;
        private final Long2ObjectOpenHashMap<TileWire.Kinds> regions = new Long2ObjectOpenHashMap<>();

        Source(UUID survey, ResourceLocation dim) {
            this.survey = survey;
            this.dim = dim;
        }

        @Nullable
        Look look(int x, int z, int step) {
            for (int i = 0; i < step * step; i++) {
                Look look = chunk(x * step + i % step, z * step + i / step);
                if (look != null) return look;
            }
            return null;
        }

        @Nullable
        private Look chunk(int cx, int cz) {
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
            return kind == null || kind.equals(Kinds.EMPTY) ? null : of(kind).raised(region.elevations()[i]);
        }
    }

    private static Look of(String kind) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now != level) {
            // Another world may give its biomes other tags.
            BY_KIND.clear();
            level = now;
        }
        return BY_KIND.computeIfAbsent(kind, InkStyle::choose);
    }

    private static Look choose(String kind) {
        switch (kind) {
            case Kinds.WATER:
                return Look.WATER;
            case Kinds.SWAMP_WATER:
                return Look.SWAMP_WATER;
            case Kinds.ICE:
                return Look.ICE;
            case Kinds.RAVINE:
                return Look.RAVINE;
            case Kinds.LAVA:
                return Look.LAVA;
            case Kinds.LAVA_SHORE:
                return Look.BEACH;
            case Kinds.END_VOID:
                return Look.VOID;
            default:
        }
        ResourceLocation id = ResourceLocation.tryParse(kind);
        if (id == null) return Look.PLAINS;
        Holder<Biome> biome = level == null ? null
                : level.registryAccess().registryOrThrow(Registries.BIOME).getHolder(ResourceKey.create(Registries.BIOME, id)).orElse(null);
        return choose(id.getPath(), biome);
    }

    /** The name decides first, because biomes of other mods rarely carry tags for more than the rough climate. */
    private static Look choose(String name, @Nullable Holder<Biome> biome) {
        boolean cold = biome != null && biome.value().getBaseTemperature() < 0.15f || has(name, "snow", "frozen", "ice", "icy", "glaci");
        if (has(name, "crimson", "warped", "fungal")) return Look.FUNGI;
        if (has(name, "basalt")) return Look.BASALT;
        if (is(biome, BiomeTags.IS_NETHER)) return Look.NETHER;
        if (is(biome, BiomeTags.IS_END)) return has(name, "highland", "midland", "chorus") ? Look.CHORUS : Look.END;
        if (has(name, "mushroom")) return Look.MUSHROOM;
        if (has(name, "cherry", "sakura", "blossom")) return Look.CHERRY;
        if (has(name, "swamp", "marsh", "bog", "mangrove", "wetland")) return Look.SWAMP;
        if (has(name, "badlands", "mesa", "canyon")) return Look.BADLANDS;
        if (has(name, "beach", "shore") || is(biome, BiomeTags.IS_BEACH)) return Look.BEACH;
        if (has(name, "dark_forest", "pale_garden")) return Look.DARK;
        if (has(name, "birch")) return Look.BIRCH;
        if (has(name, "jungle", "rainforest", "tropical") || is(biome, BiomeTags.IS_JUNGLE)) return Look.JUNGLE;
        if (has(name, "grove", "taiga", "conifer", "pine", "spruce", "redwood", "alpine_forest") || is(biome, BiomeTags.IS_TAIGA)) return cold ? Look.SNOW_FOREST : Look.CONIFER;
        if (has(name, "forest", "wood")) return cold ? Look.SNOW_FOREST : Look.FOREST;
        if (has(name, "peak", "summit", "cliff", "mountain", "volcan", "slopes")) return cold ? Look.SNOW_MOUNTAIN : Look.MOUNTAIN;
        if (has(name, "savanna", "shrubland", "steppe")) return Look.SAVANNA;
        if (has(name, "desert", "dune", "sand")) return Look.DESERT;
        if (has(name, "flower", "meadow", "bloom", "lavender")) return Look.FLOWERS;
        if (has(name, "hills", "highland", "windswept")) return Look.HILLS;
        if (is(biome, BiomeTags.IS_BADLANDS)) return Look.BADLANDS;
        if (is(biome, BiomeTags.IS_SAVANNA)) return Look.SAVANNA;
        if (is(biome, Tags.Biomes.IS_DESERT)) return Look.DESERT;
        if (is(biome, Tags.Biomes.IS_SWAMP)) return Look.SWAMP;
        if (is(biome, BiomeTags.IS_FOREST)) return cold ? Look.SNOW_FOREST : Look.FOREST;
        if (is(biome, BiomeTags.IS_MOUNTAIN)) return cold ? Look.SNOW_MOUNTAIN : Look.HILLS;
        return cold ? Look.SNOW : Look.PLAINS;
    }

    private static boolean is(@Nullable Holder<Biome> biome, net.minecraft.tags.TagKey<Biome> tag) {
        return biome != null && biome.is(tag);
    }

    private static boolean has(String name, String... parts) {
        for (String part : parts) if (name.contains(part)) return true;
        return false;
    }
}
