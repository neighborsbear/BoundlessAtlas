package bear.boundlessatlas.server;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.survey.ChunkShot;
import bear.boundlessatlas.survey.Layers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.EmptyMaps;
import pepjebs.mapatlases.utils.AtlasLookup;
import pepjebs.mapatlases.utils.MapType;

/** Keeps each travelling player's own atlas up to date. Nobody else's atlas is touched. */
public final class Cartographer {
    private static final int LOOKS_PER_TICK = 48;
    /** 128x128 chunks. */
    private static final int PAGES_PER_REGION = 64;
    private static final int NO_PAPER_NOTICE_TICKS = 600;
    private static final Map<UUID, Trackers> TRACKERS = new HashMap<>();
    private static ChunkPos[] spiral = {};
    private static int spiralRadius = -1;
    private static final ChunkPos[] CAVE_SPIRAL = makeSpiral(3);
    private static final int CAVE_REFRESH_SECONDS = 8;

    private static final class Tracker {
        int cursor;
        long center = Long.MIN_VALUE;
        long noPaperUntil;
        long nextNotice;
    }

    private record Trackers(Tracker land, Tracker caves) {
    }

    private Cartographer() {
    }

    public static boolean isAtlas(ItemStack stack) {
        return stack.is(MapAtlasesMod.MAP_ATLAS.get());
    }

    static void forget(ServerPlayer player) {
        TRACKERS.remove(player.getUUID());
    }

    static void clear() {
        TRACKERS.clear();
    }

    static void tick(ServerPlayer player) {
        watchCartographyTable(player);
        long time = player.serverLevel().getGameTime();
        if ((time + player.getId()) % 10 == 0) {
            Inventory inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.has(BoundlessAtlas.MERGE.get())) survey(player, stack);
            }
        }
        if (player.isSpectator()) return;
        ItemStack atlas = AtlasLookup.getAtlasFromPlayerByConfig(player);
        if (atlas.isEmpty() || MapAtlasItem.isLocked(atlas)) return;
        ServerLevel level = player.serverLevel();
        if (level.dimensionTypeRegistration().is(MapAtlasesMod.NON_TRACKED_DIMENSIONS)) return;
        Survey survey = survey(player, atlas);
        if (survey == null) return;
        if (player.tickCount % 40 == 0) VanillaMaps.copyStored(player, atlas, survey);
        Trackers trackers = TRACKERS.computeIfAbsent(player.getUUID(), u -> new Trackers(new Tracker(), new Tracker()));
        explore(player, level, atlas, survey, trackers.land, false);
        if (Config.CAVES.get() && Layers.underground(player)) explore(player, level, atlas, survey, trackers.caves, true);
    }

    /** The atlas's own map, started here if it has none yet. */
    @Nullable
    public static Survey survey(ServerPlayer player, ItemStack atlas) {
        SurveyStore store = SurveyStore.get(player.server);
        List<UUID> merge = atlas.get(BoundlessAtlas.MERGE.get());
        UUID id = atlas.get(BoundlessAtlas.SURVEY.get());
        if (merge == null && id != null) {
            Survey known = store.find(id);
            if (known != null || store.isUnreadable(id)) return known;
        }
        // Every atlas is somebody's own, so a stack comes apart once it is used.
        ItemStack rest = atlas.split(atlas.getCount() - 1);
        Survey survey = store.create();
        survey.contributors.add(player.getUUID());
        atlas.set(BoundlessAtlas.SURVEY.get(), survey.id);
        // Not earlier: they would stack right back together.
        if (!rest.isEmpty()) player.getInventory().placeItemBackInInventory(rest);
        if (merge != null) {
            atlas.remove(BoundlessAtlas.MERGE.get());
            for (UUID source : merge) store.transfer(new Transfer(source, survey.id, null, null, false, player.getUUID()));
        }
        return survey;
    }

    /** Map Atlases combines its own maps when two atlases meet on the table; this makes ours follow. */
    private static void watchCartographyTable(ServerPlayer player) {
        if (!(player.containerMenu instanceof CartographyTableMenu menu)) return;
        ItemStack result = menu.getSlot(CartographyTableMenu.RESULT_SLOT).getItem();
        ItemStack first = menu.getSlot(CartographyTableMenu.MAP_SLOT).getItem();
        ItemStack second = menu.getSlot(CartographyTableMenu.ADDITIONAL_SLOT).getItem();
        if (!isAtlas(result) || !isAtlas(first) || !isAtlas(second)) return;
        LinkedHashSet<UUID> sources = new LinkedHashSet<>();
        for (ItemStack stack : List.of(first, second)) {
            sources.addAll(stack.getOrDefault(BoundlessAtlas.MERGE.get(), List.of()));
            UUID id = stack.get(BoundlessAtlas.SURVEY.get());
            if (id != null) sources.add(id);
        }
        if (sources.isEmpty() || sources.size() > 16) return;
        List<UUID> list = List.copyOf(sources);
        if (list.equals(result.get(BoundlessAtlas.MERGE.get()))) return;
        result.remove(BoundlessAtlas.SURVEY.get());
        result.set(BoundlessAtlas.MERGE.get(), list);
    }

    private static void explore(ServerPlayer player, ServerLevel level, ItemStack atlas, Survey survey, Tracker tracker, boolean caves) {
        ChunkPos[] offsets = caves ? CAVE_SPIRAL : spiral(Config.RADIUS.get());
        ChunkPos center = player.chunkPosition();
        if (tracker.center != center.toLong()) {
            tracker.center = center.toLong();
            tracker.cursor = 0;
        }
        SurveyStore store = SurveyStore.get(player.server);
        ResourceLocation dim = caves ? Layers.cave(level.dimension().location()) : level.dimension().location();
        // Climbing or digging changes what is seen of a cave without a step to the side.
        int refresh = caves ? Math.min(CAVE_REFRESH_SECONDS, Config.REFRESH_SECONDS.get()) : Config.REFRESH_SECONDS.get();
        int now = (int) Math.max(1, level.getServer().overworld().getGameTime() / 20);
        int budget = Config.CHUNKS_PER_TICK.get();
        List<Net.ChunkEntry> drawn = new ArrayList<>();
        for (int looks = 0; looks < LOOKS_PER_TICK && budget > 0; looks++) {
            if (tracker.cursor >= offsets.length) {
                tracker.cursor = 0;
                break;
            }
            ChunkPos offset = offsets[tracker.cursor++];
            int cx = center.x + offset.x;
            int cz = center.z + offset.z;
            int stamp = store.stamp(survey, dim, cx, cz);
            if (stamp != 0 && now - stamp < refresh && now >= stamp) continue;
            LevelChunk chunk = ChunkArtist.loaded(level, cx, cz);
            if (chunk == null) continue;
            if (stamp == 0 && !openPage(player, atlas, survey, dim, cx, cz, tracker, level.getGameTime())) continue;
            budget--;
            ChunkShot before = stamp == 0 ? null : store.shot(survey, dim, cx, cz);
            ChunkShot shot = caves ? ChunkArtist.drawCave(level, chunk, player.getBlockY(), now, before) : ChunkArtist.draw(level, chunk, player.getBlockY(), now);
            if (before != null && Arrays.equals(before.colors(), shot.colors()) && before.kind().equals(shot.kind()) && before.elevation() == shot.elevation()) {
                store.touch(survey, dim, cx, cz, now);
                continue;
            }
            store.put(survey, dim, cx, cz, shot);
            if (survey.contributors.add(player.getUUID())) survey.changed();
            drawn.add(new Net.ChunkEntry(cx, cz, shot));
        }
        if (!drawn.isEmpty()) SurveySync.drawn(player, survey, dim, drawn);
    }

    private static boolean openPage(ServerPlayer player, ItemStack atlas, Survey survey, ResourceLocation dim, int cx, int cz, Tracker tracker, long time) {
        Survey.Dim d = survey.dims.get(dim);
        if (d != null && d.pages.containsKey(Survey.page(cx, cz))) return true;
        // The paper for the land above already covers what lies beneath.
        Survey.Dim land = Layers.isCave(dim) ? survey.dims.get(Layers.base(dim)) : null;
        if (land != null && land.pages.containsKey(Survey.page(cx, cz))) return true;
        int beyond = survey.pagesOpened - Config.FREE_PAGES.get();
        int cost = beyond < 0 ? 0 : paperFor(beyond + 1) - paperFor(beyond);
        if (cost > 0) {
            if (time < tracker.noPaperUntil) return false;
            if (!payPaper(player, atlas, cost)) {
                tracker.noPaperUntil = time + 20;
                if (time >= tracker.nextNotice) {
                    tracker.nextNotice = time + NO_PAPER_NOTICE_TICKS;
                    player.displayClientMessage(Component.translatable("message.boundless_atlas.no_paper"), true);
                }
                return false;
            }
        }
        survey.pagesOpened++;
        survey.changed();
        return true;
    }

    /** What so many pages cost in all. A sheet of paper usually lasts for several, and is due with the first of them. */
    public static int paperFor(int pages) {
        return Math.ceilDiv(pages * Config.PAPER_PER_REGION.get(), PAGES_PER_REGION);
    }

    /** Takes blank maps out of the atlas first, then paper from the inventory. Takes nothing if there is not enough. */
    public static boolean payPaper(ServerPlayer player, ItemStack atlas, int amount) {
        if (amount <= 0 || player.hasInfiniteMaterials()) return true;
        EmptyMaps blank = MapAtlasItem.getEmptyMaps(atlas);
        int fromAtlas = Math.min(amount, blank.getCount(MapType.VANILLA));
        int needed = amount - fromAtlas;
        Inventory inventory = player.getInventory();
        if (inventory.countItem(Items.PAPER) < needed) return false;
        if (fromAtlas > 0) blank.addAndAssign(atlas, MapType.VANILLA, -fromAtlas);
        if (needed > 0) inventory.clearOrCountMatchingItems(s -> s.is(Items.PAPER), needed, player.inventoryMenu.getCraftSlots());
        return true;
    }

    private static ChunkPos[] spiral(int radius) {
        if (radius != spiralRadius) {
            spiral = makeSpiral(radius);
            spiralRadius = radius;
        }
        return spiral;
    }

    private static ChunkPos[] makeSpiral(int radius) {
        List<ChunkPos> list = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) if (x * x + z * z <= radius * radius + 1) list.add(new ChunkPos(x, z));
        }
        list.sort(Comparator.comparingInt(p -> p.x * p.x + p.z * p.z));
        return list.toArray(ChunkPos[]::new);
    }
}
