package bear.boundlessatlas.survey;

/** Tile layout shared by the server store and the client textures. */
public final class Geo {
    /** Pixels along one side of a tile. A level 0 tile is 32x32 chunks at one pixel per block. */
    public static final int TILE = 512;
    public static final int REGION_SHIFT = 5;
    public static final int REGION = 1 << REGION_SHIFT;
    /** Each level halves the resolution, so one level 8 pixel is 256 blocks. */
    public static final int MAX_LEVEL = 8;
    /** From here on, a pixel covers more than one chunk. */
    public static final int CHUNK_PIXEL_LEVEL = 4;
    /** A paper page is 16x16 chunks. */
    public static final int PAGE_SHIFT = 4;

    private Geo() {
    }

    public static int tileOfChunk(int chunk, int level) {
        return chunk >> (REGION_SHIFT + level);
    }

    /** Chunk index inside its level 0 tile. */
    public static int localIndex(int cx, int cz) {
        return (cz & REGION - 1) * REGION + (cx & REGION - 1);
    }

    /** First pixel of a chunk within its tile. */
    public static int chunkPixel(int chunk, int level) {
        int local = chunk & (REGION << level) - 1;
        return level <= CHUNK_PIXEL_LEVEL ? local << (CHUNK_PIXEL_LEVEL - level) : local >> (level - CHUNK_PIXEL_LEVEL);
    }

    /** Reduces a 16x16 chunk to one pixel per 2^level blocks by picking, never by blending. */
    public static byte sample(byte[] chunk, int px, int pz, int level) {
        int size = 1 << level;
        int x0 = px << level;
        int z0 = pz << level;
        byte color = chunk[z0 * 16 + x0];
        for (int i = 1; color == 0 && i < size * size; i++) {
            color = chunk[(z0 + i / size) * 16 + x0 + i % size];
        }
        return color;
    }

    /** Writes a chunk (null clears it) into the pixels of a tile at a level of at most {@link #CHUNK_PIXEL_LEVEL}. */
    public static void writeChunk(byte[] tile, int level, int cx, int cz, byte[] chunk) {
        int size = 16 >> level;
        int x0 = chunkPixel(cx, level);
        int z0 = chunkPixel(cz, level);
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                tile[(z0 + z) * TILE + x0 + x] = chunk == null ? 0 : sample(chunk, x, z, level);
            }
        }
    }
}
