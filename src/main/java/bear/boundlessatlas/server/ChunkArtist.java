package bear.boundlessatlas.server;

import bear.boundlessatlas.survey.ChunkShot;
import bear.boundlessatlas.survey.Kinds;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/** Draws a loaded chunk the way a vanilla map does, and picks what a hand-drawn map would put there. */
final class ChunkArtist {
    private static final int RAVINE_DEPTH = 7;
    private static final int CAVE_UP = 5;
    private static final int CAVE_DOWN = 40;

    private ChunkArtist() {
    }

    static ChunkShot draw(ServerLevel level, LevelChunk chunk, int eyeY, int stamp) {
        boolean roofed = level.dimensionType().hasCeiling();
        int cx = chunk.getPos().x;
        int cz = chunk.getPos().z;
        LevelChunk north = level.getChunkSource().getChunkNow(cx, cz - 1);
        byte[] colors = new byte[256];
        Object2IntOpenHashMap<String> votes = new Object2IntOpenHashMap<>();
        long heights = 0;
        int solid = 0;
        int sea = level.getSeaLevel();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            int previous = Integer.MIN_VALUE;
            if (north != null) previous = top(level, north, pos, cx * 16 + x, cz * 16 - 1, roofed, eyeY);
            for (int z = 0; z < 16; z++) {
                int y = top(level, chunk, pos, cx * 16 + x, cz * 16 + z, roofed, eyeY);
                if (y == Integer.MIN_VALUE) {
                    votes.addTo(level.dimensionType().hasSkyLight() || roofed ? Kinds.EMPTY : Kinds.END_VOID, 16);
                    previous = y;
                    continue;
                }
                BlockState state = chunk.getBlockState(pos.setY(y));
                FluidState fluid = state.getFluidState();
                int depth = 0;
                if (!fluid.isEmpty()) {
                    while (y - depth > level.getMinBuildHeight() && !chunk.getBlockState(pos.setY(y - depth)).getFluidState().isEmpty()) depth++;
                    pos.setY(y);
                    if (!state.isFaceSturdy(level, pos, net.minecraft.core.Direction.UP)) state = fluid.createLegacyBlock();
                }
                MapColor color = state.getMapColor(level, pos);
                int odd = x + z & 1;
                MapColor.Brightness brightness = MapColor.Brightness.NORMAL;
                if (color == MapColor.WATER) {
                    double shade = depth * 0.1 + odd * 0.2;
                    if (shade < 0.5) brightness = MapColor.Brightness.HIGH;
                    else if (shade > 0.9) brightness = MapColor.Brightness.LOW;
                } else if (previous != Integer.MIN_VALUE) {
                    double slope = (y - previous) * 0.8 + (odd - 0.5) * 0.4;
                    if (slope > 0.6) brightness = MapColor.Brightness.HIGH;
                    else if (slope < -0.6) brightness = MapColor.Brightness.LOW;
                }
                colors[z * 16 + x] = color.getPackedId(brightness);
                previous = y;
                if ((x & 1) == 0 && (z & 1) == 0) {
                    vote(votes, level, pos, state, y, depth, sea, roofed);
                    heights += y - sea;
                    solid++;
                }
            }
        }
        String kind = Kinds.EMPTY;
        int best = -1;
        for (Object2IntOpenHashMap.Entry<String> entry : votes.object2IntEntrySet()) {
            if (entry.getIntValue() > best || entry.getIntValue() == best && entry.getKey().compareTo(kind) < 0) {
                kind = entry.getKey();
                best = entry.getIntValue();
            }
        }
        byte elevation = ChunkShot.NO_ELEVATION;
        if (!kind.startsWith("#") && !roofed && solid > 0) {
            int height = (int) (heights / solid);
            elevation = (byte) (height < 10 ? 0 : height < 20 ? 1 : height < 35 ? 2 : height < 50 ? 3 : 4);
        }
        return new ChunkShot(colors, stamp, kind, elevation);
    }

    /** The floor of whatever is hollow around the height of the eye. Solid rock stays blank, or as it was seen before. */
    static ChunkShot drawCave(ServerLevel level, LevelChunk chunk, int eyeY, int stamp, @Nullable ChunkShot before) {
        byte[] colors = before == null ? new byte[256] : before.colors().clone();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int water = 0;
        int lava = 0;
        int floor = 0;
        int bottom = level.getMinBuildHeight();
        for (int i = 0; i < 256; i++) {
            int x = chunk.getPos().getBlockX(i & 15);
            int z = chunk.getPos().getBlockZ(i >> 4);
            int y = Math.min(eyeY + CAVE_UP, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, i & 15, i >> 4));
            int lowest = Math.max(bottom, eyeY - CAVE_DOWN);
            while (y >= lowest && chunk.getBlockState(pos.set(x, y, z)).getMapColor(level, pos) != MapColor.NONE) y--;
            while (y >= lowest && chunk.getBlockState(pos.set(x, y, z)).getMapColor(level, pos) == MapColor.NONE) y--;
            if (y < lowest) continue;
            BlockState state = chunk.getBlockState(pos);
            MapColor.Brightness brightness = y > eyeY ? MapColor.Brightness.HIGH : y > eyeY - 7 ? MapColor.Brightness.NORMAL
                    : y > eyeY - 14 ? MapColor.Brightness.LOW : MapColor.Brightness.LOWEST;
            colors[i] = state.getMapColor(level, pos).getPackedId(brightness);
            if (state.is(Blocks.LAVA)) lava++;
            else if (!state.getFluidState().isEmpty()) water++;
            else floor++;
        }
        int open = water + lava + floor;
        String kind = open < 24 ? before == null ? Kinds.EMPTY : before.kind() : lava * 3 > open ? Kinds.LAVA : water * 2 > open ? Kinds.WATER : Kinds.RAVINE;
        return new ChunkShot(colors, stamp, kind, ChunkShot.NO_ELEVATION);
    }

    private static void vote(Object2IntOpenHashMap<String> votes, ServerLevel level, BlockPos pos, BlockState state, int y, int depth, int sea, boolean roofed) {
        Holder<Biome> biome = level.getBiome(pos);
        if (roofed) {
            if (state.is(Blocks.LAVA)) {
                votes.addTo(Kinds.LAVA, 6);
                return;
            }
            if (y <= sea + 4) {
                votes.addTo(Kinds.LAVA_SHORE, 3);
                return;
            }
        } else if (y - sea < -RAVINE_DEPTH && depth == 0) {
            votes.addTo(Kinds.RAVINE, 12);
        } else if (state.is(Blocks.LAVA)) {
            votes.addTo(Kinds.LAVA, 6);
        } else if (depth > 0) {
            votes.addTo(biome.is(Tags.Biomes.IS_SWAMP) ? Kinds.SWAMP_WATER : Kinds.WATER, 4);
        } else if (state.is(Blocks.ICE)) {
            votes.addTo(Kinds.ICE, 3);
        }
        String id = biome.unwrapKey().orElse(Biomes.PLAINS).location().toString();
        votes.addTo(id, biome.is(BiomeTags.IS_BEACH) ? 3 : 1);
    }

    /** Leaves {@code pos} on the highest block with a map colour and returns its height, or MIN_VALUE for a bottomless column. */
    private static int top(ServerLevel level, LevelChunk chunk, BlockPos.MutableBlockPos pos, int x, int z, boolean roofed, int eyeY) {
        int bottom = level.getMinBuildHeight();
        int y;
        if (roofed) {
            // Under a roof the map shows the floor of the cavern the player walks in.
            y = Math.min(eyeY + 24, bottom + level.getLogicalHeight() - 6);
            while (y > bottom && !chunk.getBlockState(pos.set(x, y, z)).isAir()) y--;
            if (y <= bottom) y = Math.min(eyeY, bottom + level.getLogicalHeight() - 1);
        } else {
            y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
        }
        while (y >= bottom) {
            if (chunk.getBlockState(pos.set(x, y, z)).getMapColor(level, pos) != MapColor.NONE) return y;
            y--;
        }
        return Integer.MIN_VALUE;
    }

    @Nullable
    static LevelChunk loaded(ServerLevel level, int cx, int cz) {
        return level.getChunkSource().getChunkNow(cx, cz);
    }
}
