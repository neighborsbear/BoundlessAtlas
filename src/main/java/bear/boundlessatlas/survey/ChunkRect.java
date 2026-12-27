package bear.boundlessatlas.survey;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Chunk coordinates, both ends included. */
public record ChunkRect(int minX, int minZ, int maxX, int maxZ) {
    public static final Codec<ChunkRect> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("min_x").forGetter(ChunkRect::minX),
            Codec.INT.fieldOf("min_z").forGetter(ChunkRect::minZ),
            Codec.INT.fieldOf("max_x").forGetter(ChunkRect::maxX),
            Codec.INT.fieldOf("max_z").forGetter(ChunkRect::maxZ)
    ).apply(i, ChunkRect::new));
    public static final StreamCodec<ByteBuf, ChunkRect> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ChunkRect::minX, ByteBufCodecs.INT, ChunkRect::minZ,
            ByteBufCodecs.INT, ChunkRect::maxX, ByteBufCodecs.INT, ChunkRect::maxZ, ChunkRect::new);

    public static ChunkRect of(int x1, int z1, int x2, int z2) {
        return new ChunkRect(Math.min(x1, x2), Math.min(z1, z2), Math.max(x1, x2), Math.max(z1, z2));
    }

    public int width() {
        return maxX - minX + 1;
    }

    public int height() {
        return maxZ - minZ + 1;
    }

    public boolean contains(int cx, int cz) {
        return cx >= minX && cx <= maxX && cz >= minZ && cz <= maxZ;
    }

    public ChunkRect union(ChunkRect o) {
        return new ChunkRect(Math.min(minX, o.minX), Math.min(minZ, o.minZ), Math.max(maxX, o.maxX), Math.max(maxZ, o.maxZ));
    }

    /** True if the two overlap or share part of an edge; touching only at a corner does not count. */
    public boolean joins(ChunkRect o) {
        int overlapX = Math.min(maxX, o.maxX) - Math.max(minX, o.minX) + 1;
        int overlapZ = Math.min(maxZ, o.maxZ) - Math.max(minZ, o.minZ) + 1;
        return overlapX >= 0 && overlapZ >= 0 && (overlapX > 0 || overlapZ > 0);
    }
}
