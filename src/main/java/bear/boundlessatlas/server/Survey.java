package bear.boundlessatlas.server;

import bear.boundlessatlas.survey.ChunkRect;
import bear.boundlessatlas.survey.Geo;
import bear.boundlessatlas.survey.Pin;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;

/** The index of one personal map: an atlas or a cut-out sheet. The drawing itself lives in {@link Tile}s. */
public final class Survey {
    public final UUID id;
    public final Set<UUID> contributors = new LinkedHashSet<>();
    public final Map<ResourceLocation, Dim> dims = new LinkedHashMap<>();
    public final List<Pin> pins = new ArrayList<>();
    /** Pages opened over the whole life of the map; the first few are free. */
    /** Vanilla maps inside the atlas that were copied already. */
    final Set<Integer> copiedMaps = new LinkedHashSet<>();
    public int pagesOpened;
    public int credit;
    boolean dirty = true;
    /** Bumped whenever something a map screen shows besides terrain changes. */
    int revision;

    Survey(UUID id) {
        this.id = id;
    }

    /** Regions and pages hold the number of explored chunks inside them. */
    public static final class Dim {
        public final Long2IntOpenHashMap regions = new Long2IntOpenHashMap();
        public final Long2IntOpenHashMap pages = new Long2IntOpenHashMap();
        public int chunks;

        /** Region-aligned chunk bounds, or null if nothing is explored. */
        public ChunkRect bounds() {
            if (regions.isEmpty()) return null;
            int minX = Integer.MAX_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxZ = Integer.MIN_VALUE;
            LongIterator it = regions.keySet().iterator();
            while (it.hasNext()) {
                long key = it.nextLong();
                minX = Math.min(minX, ChunkPos.getX(key));
                minZ = Math.min(minZ, ChunkPos.getZ(key));
                maxX = Math.max(maxX, ChunkPos.getX(key));
                maxZ = Math.max(maxZ, ChunkPos.getZ(key));
            }
            return new ChunkRect(minX * Geo.REGION, minZ * Geo.REGION, maxX * Geo.REGION + Geo.REGION - 1, maxZ * Geo.REGION + Geo.REGION - 1);
        }

        void count(int cx, int cz, int change) {
            add(regions, ChunkPos.asLong(cx >> Geo.REGION_SHIFT, cz >> Geo.REGION_SHIFT), change);
            add(pages, page(cx, cz), change);
            chunks += change;
        }

        private static void add(Long2IntOpenHashMap map, long key, int change) {
            if (map.addTo(key, change) + change <= 0) map.remove(key);
        }
    }

    public static long page(int cx, int cz) {
        return ChunkPos.asLong(cx >> Geo.PAGE_SHIFT, cz >> Geo.PAGE_SHIFT);
    }

    public Dim dim(ResourceLocation dim) {
        return dims.computeIfAbsent(dim, d -> new Dim());
    }

    public int chunks() {
        int sum = 0;
        for (Dim dim : dims.values()) sum += dim.chunks;
        return sum;
    }

    public void changed() {
        dirty = true;
        revision++;
    }

    public int revision() {
        return revision;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag people = new ListTag();
        contributors.forEach(p -> people.add(NbtUtils.createUUID(p)));
        tag.put("contributors", people);
        CompoundTag dimsTag = new CompoundTag();
        dims.forEach((id, dim) -> {
            CompoundTag d = new CompoundTag();
            saveCounts(d, "regions", dim.regions);
            saveCounts(d, "pages", dim.pages);
            dimsTag.put(id.toString(), d);
        });
        tag.put("dims", dimsTag);
        ListTag pinsTag = new ListTag();
        pins.forEach(p -> pinsTag.add(p.save()));
        tag.put("pins", pinsTag);
        tag.putIntArray("copied_maps", List.copyOf(copiedMaps));
        tag.putInt("opened", pagesOpened);
        tag.putInt("credit", credit);
        return tag;
    }

    private static void saveCounts(CompoundTag tag, String name, Long2IntOpenHashMap map) {
        long[] keys = map.keySet().toLongArray();
        int[] counts = new int[keys.length];
        for (int i = 0; i < keys.length; i++) counts[i] = map.get(keys[i]);
        tag.putLongArray(name, keys);
        tag.putIntArray(name + "_n", counts);
    }

    private static void loadCounts(CompoundTag tag, String name, Long2IntOpenHashMap map) {
        long[] keys = tag.getLongArray(name);
        int[] counts = tag.getIntArray(name + "_n");
        for (int i = 0; i < Math.min(keys.length, counts.length); i++) map.put(keys[i], counts[i]);
    }

    static Survey load(UUID id, CompoundTag tag) {
        Survey survey = new Survey(id);
        for (Tag person : tag.getList("contributors", Tag.TAG_INT_ARRAY)) survey.contributors.add(NbtUtils.loadUUID(person));
        CompoundTag dimsTag = tag.getCompound("dims");
        for (String key : dimsTag.getAllKeys()) {
            CompoundTag d = dimsTag.getCompound(key);
            Dim dim = survey.dim(ResourceLocation.parse(key));
            loadCounts(d, "regions", dim.regions);
            loadCounts(d, "pages", dim.pages);
            for (int count : dim.regions.values()) dim.chunks += count;
        }
        ListTag pinsTag = tag.getList("pins", Tag.TAG_COMPOUND);
        for (int i = 0; i < pinsTag.size(); i++) survey.pins.add(Pin.load(pinsTag.getCompound(i)));
        for (int map : tag.getIntArray("copied_maps")) survey.copiedMaps.add(map);
        survey.pagesOpened = tag.getInt("opened");
        survey.credit = tag.getInt("credit");
        survey.dirty = false;
        return survey;
    }
}
