package bear.boundlessatlas.survey;

import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * What an atlas remembers about one chunk.
 *
 * @param colors    16x16 packed map colours, row by row; 0 is empty space
 * @param stamp     when it was drawn, in seconds of world time; never 0
 * @param kind      biome id, or one of the {@code #} features in {@link Kinds}
 * @param elevation 0 to 4 above sea level, or {@link #NO_ELEVATION}
 */
public record ChunkShot(byte[] colors, int stamp, String kind, byte elevation) {
    public static final byte NO_ELEVATION = 7;

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeBytes(colors);
        buf.writeVarInt(stamp);
        buf.writeUtf(kind);
        buf.writeByte(elevation);
    }

    public static ChunkShot read(RegistryFriendlyByteBuf buf) {
        byte[] colors = new byte[256];
        buf.readBytes(colors);
        return new ChunkShot(colors, buf.readVarInt(), buf.readUtf(), buf.readByte());
    }
}
