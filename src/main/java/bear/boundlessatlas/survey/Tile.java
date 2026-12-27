package bear.boundlessatlas.survey;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** One stored square of map. Only level 0 tiles know about individual chunks. */
public final class Tile {
    private static final int CHUNKS = Geo.REGION * Geo.REGION;

    public final int level;
    public final byte[] pixels;
    /** 0 where the chunk is unexplored. */
    public final int[] stamps;
    public final short[] kinds;
    public final byte[] elevations;
    public final List<String> palette;
    /** Changed since it was last handed to the writer. */
    public boolean dirty;

    public Tile(int level) {
        this(level, new byte[Geo.TILE * Geo.TILE], level == 0 ? new int[CHUNKS] : null, level == 0 ? new short[CHUNKS] : null,
                level == 0 ? new byte[CHUNKS] : null, new ArrayList<>());
    }

    private Tile(int level, byte[] pixels, int[] stamps, short[] kinds, byte[] elevations, List<String> palette) {
        this.level = level;
        this.pixels = pixels;
        this.stamps = stamps;
        this.kinds = kinds;
        this.elevations = elevations;
        this.palette = palette;
    }

    public Tile snapshot() {
        return new Tile(level, pixels.clone(), level == 0 ? stamps.clone() : null, level == 0 ? kinds.clone() : null,
                level == 0 ? elevations.clone() : null, new ArrayList<>(palette));
    }

    public boolean has(int cx, int cz) {
        return stamps[Geo.localIndex(cx, cz)] != 0;
    }

    public ChunkShot shot(int cx, int cz) {
        int i = Geo.localIndex(cx, cz);
        if (stamps[i] == 0) return null;
        byte[] colors = new byte[256];
        int x0 = Geo.chunkPixel(cx, 0);
        int z0 = Geo.chunkPixel(cz, 0);
        for (int z = 0; z < 16; z++) System.arraycopy(pixels, (z0 + z) * Geo.TILE + x0, colors, z * 16, 16);
        return new ChunkShot(colors, stamps[i], palette.get(kinds[i]), elevations[i]);
    }

    public void put(int cx, int cz, ChunkShot shot) {
        int i = Geo.localIndex(cx, cz);
        stamps[i] = shot == null ? 0 : shot.stamp();
        if (shot != null) {
            int kind = palette.indexOf(shot.kind());
            if (kind < 0) {
                kind = palette.size();
                palette.add(shot.kind());
            }
            kinds[i] = (short) kind;
            elevations[i] = shot.elevation();
        }
        Geo.writeChunk(pixels, 0, cx, cz, shot == null ? null : shot.colors());
        dirty = true;
    }

    public int explored() {
        int count = 0;
        for (int stamp : stamps) if (stamp != 0) count++;
        return count;
    }

    public byte[] encode() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(1 << 15);
        Deflater deflater = new Deflater(Deflater.BEST_SPEED);
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(bytes, deflater))) {
            out.write(pixels);
            if (level == 0) writeInfo(out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } finally {
            deflater.end();
        }
        return bytes.toByteArray();
    }

    private void writeInfo(DataOutputStream out) throws IOException {
        for (int stamp : stamps) out.writeInt(stamp);
        for (short kind : kinds) out.writeShort(kind);
        out.write(elevations);
        out.writeShort(palette.size());
        for (String kind : palette) out.writeUTF(kind);
    }

    public static Tile decode(int level, byte[] data) throws IOException {
        Tile tile = new Tile(level);
        try (DataInputStream in = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(data)))) {
            in.readFully(tile.pixels);
            if (level == 0) {
                for (int i = 0; i < CHUNKS; i++) tile.stamps[i] = in.readInt();
                for (int i = 0; i < CHUNKS; i++) tile.kinds[i] = in.readShort();
                in.readFully(tile.elevations);
                int size = in.readUnsignedShort();
                for (int i = 0; i < size; i++) tile.palette.add(in.readUTF());
                for (int i = 0; i < CHUNKS; i++) {
                    if (tile.stamps[i] != 0 && (tile.kinds[i] < 0 || tile.kinds[i] >= size)) throw new IOException("Bad chunk kind");
                }
            }
        }
        return tile;
    }
}
