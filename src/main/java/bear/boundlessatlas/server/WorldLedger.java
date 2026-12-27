package bear.boundlessatlas.server;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** World-wide bookkeeping: unfinished transfers, and which pages have already been brought together once. */
final class WorldLedger extends SavedData {
    final Deque<Transfer> queue = new ArrayDeque<>();
    final Map<ResourceLocation, LongOpenHashSet> joined = new HashMap<>();

    static WorldLedger get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(WorldLedger::new, WorldLedger::load), "boundless_atlas");
    }

    private static WorldLedger load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldLedger ledger = new WorldLedger();
        ListTag list = tag.getList("queue", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) ledger.queue.add(Transfer.load(list.getCompound(i)));
        CompoundTag joinedTag = tag.getCompound("joined");
        for (String key : joinedTag.getAllKeys()) ledger.joined.put(ResourceLocation.parse(key), new LongOpenHashSet(joinedTag.getLongArray(key)));
        return ledger;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        queue.forEach(t -> list.add(t.save()));
        tag.put("queue", list);
        CompoundTag joinedTag = new CompoundTag();
        joined.forEach((dim, pages) -> joinedTag.putLongArray(dim.toString(), pages.toLongArray()));
        tag.put("joined", joinedTag);
        return tag;
    }
}
