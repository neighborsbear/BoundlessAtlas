package bear.boundlessatlas.net;

import bear.boundlessatlas.survey.Geo;
import bear.boundlessatlas.survey.Tile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** Packs what a client needs of a tile. */
public final class TileWire {
    /** Per chunk of a region: the terrain kind (null if unexplored) and elevation. */
    public record Kinds(String[] kinds, byte[] elevations) {
    }

    private TileWire() {
    }

    public static byte[] picture(byte[] pixels) {
        return deflate(out -> out.write(pixels));
    }

    public static byte[] readPicture(byte[] data) throws IOException {
        byte[] pixels = new byte[Geo.TILE * Geo.TILE];
        try (DataInputStream in = inflate(data)) {
            in.readFully(pixels);
        }
        return pixels;
    }

    public static byte[] kinds(Tile tile) {
        return deflate(out -> {
            out.writeShort(tile.palette.size());
            for (String kind : tile.palette) out.writeUTF(kind);
            for (int i = 0; i < tile.stamps.length; i++) out.writeShort(tile.stamps[i] == 0 ? -1 : tile.kinds[i]);
            out.write(tile.elevations);
        });
    }

    public static Kinds readKinds(byte[] data) throws IOException {
        try (DataInputStream in = inflate(data)) {
            String[] palette = new String[in.readUnsignedShort()];
            for (int i = 0; i < palette.length; i++) palette[i] = in.readUTF();
            Kinds result = new Kinds(new String[Geo.REGION * Geo.REGION], new byte[Geo.REGION * Geo.REGION]);
            for (int i = 0; i < result.kinds.length; i++) {
                int kind = in.readShort();
                if (kind >= 0) result.kinds[i] = palette[kind];
            }
            in.readFully(result.elevations);
            return result;
        }
    }

    private interface Body {
        void write(DataOutputStream out) throws IOException;
    }

    private static byte[] deflate(Body body) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(1 << 15);
        Deflater deflater = new Deflater(Deflater.BEST_SPEED);
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(bytes, deflater))) {
            body.write(out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } finally {
            deflater.end();
        }
        return bytes.toByteArray();
    }

    private static DataInputStream inflate(byte[] data) {
        return new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(data)));
    }
}
