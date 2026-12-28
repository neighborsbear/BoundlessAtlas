package bear.boundlessatlas.server;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.survey.ChunkRect;
import bear.boundlessatlas.survey.ChunkShot;
import bear.boundlessatlas.survey.Geo;
import bear.boundlessatlas.survey.Layers;
import bear.boundlessatlas.survey.Pin;
import bear.boundlessatlas.survey.Tile;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

/** Every map of a world, on disk with the tiles in use kept in memory. Server thread only, apart from file writes. */
public final class SurveyStore {
    private static final int MAX_TILES = 160;
    private static final long TRANSFER_BUDGET_NANOS = 8_000_000L;
    private static SurveyStore instance;

    private record TileKey(UUID survey, ResourceLocation dim, int level, int x, int z) {
    }

    private final MinecraftServer server;
    private final Path root;
    private final WorldLedger ledger;
    private final Map<UUID, Survey> surveys = new HashMap<>();
    private final Set<UUID> unreadable = new HashSet<>();
    private final LinkedHashMap<TileKey, Tile> tiles = new LinkedHashMap<>(256, 0.75f, true);
    /** Tiles handed to the writer but not on disk yet. */
    private final Map<TileKey, Tile> writing = new ConcurrentHashMap<>();
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> new Thread(r, "Boundless Atlas IO"));
    private Running running;

    private static final class Running {
        final Transfer transfer;
        final Deque<Map.Entry<ResourceLocation, Long>> regions = new ArrayDeque<>();
        int joinedPages;

        Running(Transfer transfer) {
            this.transfer = transfer;
        }
    }

    private SurveyStore(MinecraftServer server) {
        this.server = server;
        this.root = server.getWorldPath(LevelResource.ROOT).resolve("boundless_atlas");
        this.ledger = WorldLedger.get(server);
    }

    public static SurveyStore get(MinecraftServer server) {
        if (instance == null || instance.server != server) instance = new SurveyStore(server);
        return instance;
    }

    /** Null before the store was first used. */
    @Nullable
    static SurveyStore current() {
        return instance;
    }

    public Survey create() {
        Survey survey = new Survey(UUID.randomUUID());
        surveys.put(survey.id, survey);
        return survey;
    }

    /** Null if there is no such map, as with an item from another world. */
    @Nullable
    public Survey find(UUID id) {
        Survey survey = surveys.get(id);
        if (survey != null) return survey;
        Path file = root.resolve(id.toString()).resolve("survey.dat");
        if (unreadable.contains(id) || !Files.isRegularFile(file)) return null;
        try {
            survey = Survey.load(id, NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
        } catch (IOException | RuntimeException e) {
            BoundlessAtlas.LOGGER.error("Could not read map {}", id, e);
            unreadable.add(id);
            return null;
        }
        surveys.put(id, survey);
        if (survey.credit > 0) Rumours.consider(id);
        return survey;
    }

    /** True if the map's file is there but damaged, so its item should be left alone. */
    public boolean isUnreadable(UUID id) {
        return unreadable.contains(id);
    }

    // Tiles

    private Path path(TileKey key) {
        return root.resolve(key.survey.toString()).resolve(key.dim.getNamespace()).resolve(key.dim.getPath().replace('/', '+'))
                .resolve(Integer.toString(key.level)).resolve(key.x + "_" + key.z + ".tile");
    }

    /** Null if the tile does not exist and {@code create} is false. */
    @Nullable
    public Tile tile(Survey survey, ResourceLocation dim, int level, int x, int z, boolean create) {
        TileKey key = new TileKey(survey.id, dim, level, x, z);
        Tile tile = tiles.get(key);
        if (tile != null) return tile;
        tile = writing.get(key);
        // The writer still reads its copy, so changes need another one.
        if (tile != null) tile = tile.snapshot();
        if (tile == null) {
            Path file = path(key);
            if (Files.isRegularFile(file)) {
                try {
                    tile = Tile.decode(level, Files.readAllBytes(file));
                } catch (IOException e) {
                    BoundlessAtlas.LOGGER.error("Could not read map tile {}", file, e);
                    try {
                        Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException ignored) {
                        // It is reported again next time.
                    }
                }
            }
        }
        if (tile == null) {
            if (!create) return null;
            tile = new Tile(level);
        }
        tiles.put(key, tile);
        if (tiles.size() > MAX_TILES) {
            Iterator<Map.Entry<TileKey, Tile>> it = tiles.entrySet().iterator();
            Map.Entry<TileKey, Tile> eldest = it.next();
            it.remove();
            if (eldest.getValue().dirty) write(eldest.getKey(), eldest.getValue());
        }
        return tile;
    }

    private void write(TileKey key, Tile tile) {
        tile.dirty = false;
        writing.put(key, tile);
        Path file = path(key);
        writer.execute(() -> {
            try {
                replace(file, tile.encode());
            } catch (IOException | RuntimeException e) {
                BoundlessAtlas.LOGGER.error("Could not save map tile {}", file, e);
            } finally {
                writing.remove(key, tile);
            }
        });
    }

    private static void replace(Path file, byte[] data) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(temp, data);
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    @Nullable
    public ChunkShot shot(Survey survey, ResourceLocation dim, int cx, int cz) {
        Tile tile = tile(survey, dim, 0, Geo.tileOfChunk(cx, 0), Geo.tileOfChunk(cz, 0), false);
        return tile == null ? null : tile.shot(cx, cz);
    }

    /** 0 if the chunk is unexplored. */
    public int stamp(Survey survey, ResourceLocation dim, int cx, int cz) {
        Survey.Dim d = survey.dims.get(dim);
        if (d == null || !d.regions.containsKey(ChunkPos.asLong(cx >> Geo.REGION_SHIFT, cz >> Geo.REGION_SHIFT))) return 0;
        Tile tile = tile(survey, dim, 0, Geo.tileOfChunk(cx, 0), Geo.tileOfChunk(cz, 0), false);
        return tile == null ? 0 : tile.stamps[Geo.localIndex(cx, cz)];
    }

    /** Notes that a chunk was looked at again and still looks the same. */
    public void touch(Survey survey, ResourceLocation dim, int cx, int cz, int stamp) {
        Tile tile = tile(survey, dim, 0, Geo.tileOfChunk(cx, 0), Geo.tileOfChunk(cz, 0), false);
        if (tile == null || !tile.has(cx, cz)) return;
        tile.stamps[Geo.localIndex(cx, cz)] = stamp;
        tile.dirty = true;
    }

    /** Draws a chunk, or erases it if {@code shot} is null. */
    public void put(Survey survey, ResourceLocation dim, int cx, int cz, @Nullable ChunkShot shot) {
        Tile base = tile(survey, dim, 0, Geo.tileOfChunk(cx, 0), Geo.tileOfChunk(cz, 0), true);
        boolean had = base.has(cx, cz);
        if (!had && shot == null) return;
        base.put(cx, cz, shot);
        if (had != (shot != null)) {
            survey.dim(dim).count(cx, cz, had ? -1 : 1);
            survey.changed();
        }
        byte[] colors = shot == null ? null : shot.colors();
        for (int level = 1; level <= Geo.CHUNK_PIXEL_LEVEL; level++) {
            Tile tile = tile(survey, dim, level, Geo.tileOfChunk(cx, level), Geo.tileOfChunk(cz, level), true);
            Geo.writeChunk(tile.pixels, level, cx, cz, colors);
            tile.dirty = true;
        }
        for (int level = Geo.CHUNK_PIXEL_LEVEL + 1; level <= Geo.MAX_LEVEL; level++) {
            Tile child = tile(survey, dim, level - 1, Geo.tileOfChunk(cx, level - 1), Geo.tileOfChunk(cz, level - 1), true);
            Tile tile = tile(survey, dim, level, Geo.tileOfChunk(cx, level), Geo.tileOfChunk(cz, level), true);
            int childX = Geo.chunkPixel(cx, level - 1) & ~1;
            int childZ = Geo.chunkPixel(cz, level - 1) & ~1;
            int at = childZ * Geo.TILE + childX;
            byte color = child.pixels[at];
            if (color == 0) color = child.pixels[at + 1];
            if (color == 0) color = child.pixels[at + Geo.TILE];
            if (color == 0) color = child.pixels[at + Geo.TILE + 1];
            int target = Geo.chunkPixel(cz, level) * Geo.TILE + Geo.chunkPixel(cx, level);
            if (tile.pixels[target] == color) break;
            tile.pixels[target] = color;
            tile.dirty = true;
        }
    }

    // Transfers

    public void transfer(Transfer transfer) {
        ledger.queue.add(transfer);
        ledger.setDirty();
    }

    public boolean busy(UUID survey) {
        for (Transfer t : ledger.queue) if (t.to().equals(survey) || t.move() && t.from().equals(survey)) return true;
        return false;
    }

    public void tick() {
        if (ledger.queue.isEmpty()) return;
        long end = System.nanoTime() + TRANSFER_BUDGET_NANOS;
        do {
            step();
        } while (!ledger.queue.isEmpty() && System.nanoTime() < end);
    }

    /** Moves one region of the oldest transfer. */
    private void step() {
        Transfer transfer = ledger.queue.peek();
        Survey from = find(transfer.from());
        Survey to = find(transfer.to());
        if (from == null || to == null || from == to) {
            BoundlessAtlas.LOGGER.warn("Skipping a transfer between missing maps: {}", transfer);
            finish(to);
            return;
        }
        if (running == null || running.transfer != transfer) {
            running = new Running(transfer);
            from.dims.forEach((dim, data) -> {
                if (transfer.dim() != null && !transfer.dim().equals(dim)) return;
                for (long region : data.regions.keySet()) {
                    if (transfer.rect() == null || overlaps(transfer.rect(), region)) running.regions.add(Map.entry(dim, region));
                }
            });
            to.contributors.addAll(from.contributors);
            if (transfer.by() != null && from.credit > 0) {
                to.credit += from.credit;
                from.credit = 0;
                from.changed();
            }
            transferPins(from, to, transfer);
            to.changed();
        }
        Map.Entry<ResourceLocation, Long> next = running.regions.poll();
        if (next == null) {
            if (running.joinedPages > 0) {
                to.credit += running.joinedPages;
                to.changed();
            }
            finish(to);
            return;
        }
        transferRegion(from, to, transfer, next.getKey(), next.getValue());
    }

    private static boolean overlaps(ChunkRect rect, long region) {
        int x = ChunkPos.getX(region) * Geo.REGION;
        int z = ChunkPos.getZ(region) * Geo.REGION;
        return x <= rect.maxX() && x + Geo.REGION > rect.minX() && z <= rect.maxZ() && z + Geo.REGION > rect.minZ();
    }

    private void transferRegion(Survey from, Survey to, Transfer transfer, ResourceLocation dim, long region) {
        int rx = ChunkPos.getX(region);
        int rz = ChunkPos.getZ(region);
        boolean joining = transfer.by() != null && from.contributors.stream().anyMatch(p -> !p.equals(transfer.by()));
        LongOpenHashSet joined = joining ? ledger.joined.computeIfAbsent(dim, d -> new LongOpenHashSet()) : null;
        for (int i = 0; i < Geo.REGION * Geo.REGION; i++) {
            int cx = rx * Geo.REGION + i % Geo.REGION;
            int cz = rz * Geo.REGION + i / Geo.REGION;
            if (transfer.rect() != null && !transfer.rect().contains(cx, cz)) continue;
            ChunkShot shot = shot(from, dim, cx, cz);
            if (shot == null) continue;
            int existing = stamp(to, dim, cx, cz);
            if (existing < shot.stamp()) put(to, dim, cx, cz, shot);
            if (existing == 0 && joining && joined.add(Survey.page(cx, cz))) {
                running.joinedPages++;
                ledger.setDirty();
            }
            if (transfer.move()) put(from, dim, cx, cz, null);
        }
    }

    private static void transferPins(Survey from, Survey to, Transfer transfer) {
        Set<Pin> known = new HashSet<>(to.pins);
        List<Pin> taken = from.pins.stream().filter(p -> (transfer.dim() == null || Layers.base(transfer.dim()).equals(p.dim()))
                && (transfer.rect() == null || transfer.rect().contains(p.x() >> 4, p.z() >> 4))).toList();
        for (Pin pin : taken) if (known.add(pin)) to.pins.add(pin);
        if (transfer.move() && !taken.isEmpty()) {
            from.pins.removeAll(taken);
            from.changed();
        }
    }

    private void finish(@Nullable Survey to) {
        Transfer done = ledger.queue.poll();
        ledger.setDirty();
        running = null;
        SurveySync.redrawn(server, done.to());
        if (done.move()) SurveySync.redrawn(server, done.from());
        if (to != null && to.credit > 0) Rumours.consider(to.id);
    }

    // Saving

    public void save() {
        tiles.forEach((key, tile) -> {
            if (tile.dirty) {
                tile.dirty = false;
                write(key, tile.snapshot());
            }
        });
        surveys.values().forEach(survey -> {
            if (!survey.dirty) return;
            survey.dirty = false;
            CompoundTag tag = survey.save();
            Path file = root.resolve(survey.id.toString()).resolve("survey.dat");
            writer.execute(() -> {
                try {
                    Files.createDirectories(file.getParent());
                    Path temp = file.resolveSibling("survey.dat.tmp");
                    NbtIo.writeCompressed(tag, temp);
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException | RuntimeException e) {
                    BoundlessAtlas.LOGGER.error("Could not save map {}", file, e);
                }
            });
        });
    }

    static void close() {
        if (instance == null) return;
        SurveyStore store = instance;
        instance = null;
        store.save();
        store.writer.shutdown();
        try {
            if (!store.writer.awaitTermination(60, TimeUnit.SECONDS)) BoundlessAtlas.LOGGER.error("Maps were still being saved after a minute");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
