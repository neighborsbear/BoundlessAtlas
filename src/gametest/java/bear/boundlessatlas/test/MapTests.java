package bear.boundlessatlas.test;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.net.TileWire;
import bear.boundlessatlas.server.MapActions;
import bear.boundlessatlas.server.Survey;
import bear.boundlessatlas.server.SurveyStore;
import bear.boundlessatlas.server.Transfer;
import bear.boundlessatlas.survey.ChunkRect;
import bear.boundlessatlas.survey.ChunkShot;
import bear.boundlessatlas.survey.Geo;
import bear.boundlessatlas.survey.Layers;
import bear.boundlessatlas.survey.Pin;
import bear.boundlessatlas.survey.SheetInfo;
import bear.boundlessatlas.survey.Tile;
import bear.boundlessatlas.world.WallMap;
import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.utils.MapType;

/** Runs with the real Map Atlases, so its hooks are covered too. */
@GameTestHolder("boundless_atlas_test")
@PrefixGameTestTemplate(false)
public final class MapTests {
    private static final ResourceLocation DIM = ResourceLocation.withDefaultNamespace("overworld");

    private static ChunkShot shot(int color, int stamp) {
        byte[] colors = new byte[256];
        Arrays.fill(colors, (byte) color);
        return new ChunkShot(colors, stamp, "minecraft:plains", (byte) 1);
    }

    private static SurveyStore store(GameTestHelper helper) {
        return SurveyStore.get(helper.getLevel().getServer());
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "tester"));
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 2, 4))));
        return player;
    }

    private static ItemStack atlas(Survey survey) {
        ItemStack stack = new ItemStack(MapAtlasesMod.MAP_ATLAS.get());
        if (survey != null) stack.set(BoundlessAtlas.SURVEY.get(), survey.id);
        return stack;
    }

    private static UUID id(ItemStack atlas) {
        return atlas.get(BoundlessAtlas.SURVEY.get());
    }

    private static ItemStack sheet(Survey survey, ChunkRect rect) {
        ItemStack stack = new ItemStack(BoundlessAtlas.MAP_SHEET.get());
        stack.set(BoundlessAtlas.SHEET.get(), new SheetInfo(survey.id, DIM, rect, rect.width() * rect.height()));
        return stack;
    }

    private static Survey drawn(SurveyStore store, ChunkRect rect, int color, int stamp) {
        Survey survey = store.create();
        for (int z = rect.minZ(); z <= rect.maxZ(); z++) for (int x = rect.minX(); x <= rect.maxX(); x++) store.put(survey, DIM, x, z, shot(color, stamp));
        return survey;
    }

    private static byte pixel(SurveyStore store, Survey survey, int level, int cx, int cz) {
        Tile tile = store.tile(survey, DIM, level, Geo.tileOfChunk(cx, level), Geo.tileOfChunk(cz, level), false);
        return tile == null ? 0 : tile.pixels[Geo.chunkPixel(cz, level) * Geo.TILE + Geo.chunkPixel(cx, level)];
    }

    @GameTest(template = "floor")
    public static void everyZoomShowsAChunkAnywhereInTheWorld(GameTestHelper helper) {
        SurveyStore store = store(helper);
        Survey survey = store.create();
        int[][] places = {{0, 0}, {-1, -1}, {31, 32}, {-33, 700}, {1874999, -1875000}};
        for (int[] p : places) store.put(survey, DIM, p[0], p[1], shot(41, 5));
        for (int[] p : places) {
            for (int level = 0; level <= Geo.MAX_LEVEL; level++) {
                helper.assertTrue(pixel(store, survey, level, p[0], p[1]) == 41, "level " + level + " misses chunk " + Arrays.toString(p));
            }
        }
        helper.assertTrue(survey.chunks() == places.length, "chunk count is " + survey.chunks());
        for (int[] p : places) store.put(survey, DIM, p[0], p[1], null);
        for (int[] p : places) for (int level = 0; level <= Geo.MAX_LEVEL; level++) helper.assertTrue(pixel(store, survey, level, p[0], p[1]) == 0, "level " + level + " kept a cut chunk");
        helper.assertTrue(survey.chunks() == 0 && survey.dims.get(DIM).regions.isEmpty() && survey.dims.get(DIM).pages.isEmpty(), "counts left over");
        helper.succeed();
    }

    /** Far more tiles than are kept in memory, so most have to come back from disk. */
    @GameTest(template = "floor", timeoutTicks = 400)
    public static void largeMapsSurviveLeavingMemory(GameTestHelper helper) {
        SurveyStore store = store(helper);
        Survey survey = store.create();
        for (int i = 0; i < 400; i++) store.put(survey, DIM, (i % 20) * 32, (i / 20) * 32, shot(i % 60 * 4 + 4, i + 1));
        store.save();
        for (int i = 0; i < 400; i++) {
            ChunkShot shot = store.shot(survey, DIM, (i % 20) * 32, (i / 20) * 32);
            helper.assertTrue(shot != null && shot.stamp() == i + 1 && (shot.colors()[7] & 0xFF) == i % 60 * 4 + 4, "chunk " + i + " was lost");
        }
        helper.succeed();
    }

    @GameTest(template = "floor")
    public static void tilesPackAndUnpack(GameTestHelper helper) throws IOException {
        Tile tile = new Tile(0);
        tile.put(3, 4, shot(100, 9));
        Tile back = Tile.decode(0, tile.encode());
        helper.assertTrue(Arrays.equals(tile.pixels, back.pixels) && back.shot(3, 4).kind().equals("minecraft:plains"), "stored tile differs");
        helper.assertTrue(Arrays.equals(TileWire.readPicture(TileWire.picture(tile.pixels)), tile.pixels), "sent picture differs");
        TileWire.Kinds kinds = TileWire.readKinds(TileWire.kinds(tile));
        helper.assertTrue("minecraft:plains".equals(kinds.kinds()[Geo.localIndex(3, 4)]) && kinds.kinds()[0] == null, "sent kinds differ");
        helper.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 400)
    public static void newerDrawingWinsAndSourcesStayPersonal(GameTestHelper helper) {
        SurveyStore store = store(helper);
        Survey old = drawn(store, new ChunkRect(0, 0, 3, 3), 40, 10);
        Survey fresh = drawn(store, new ChunkRect(2, 2, 5, 5), 80, 20);
        Survey both = store.create();
        store.transfer(new Transfer(fresh.id, both.id, null, null, false, null));
        store.transfer(new Transfer(old.id, both.id, null, null, false, null));
        helper.succeedWhen(() -> {
            helper.assertTrue(!store.busy(both.id), "still drawing");
            helper.assertTrue(both.chunks() == 28, "expected 28 chunks, got " + both.chunks());
            helper.assertTrue(pixel(store, both, 0, 2, 2) == 80 && pixel(store, both, 0, 0, 0) == 40, "older drawing won");
            helper.assertTrue(old.chunks() == 16 && fresh.chunks() == 16 && pixel(store, old, 0, 2, 2) == 40, "a source changed");
        });
    }

    @GameTest(template = "floor", timeoutTicks = 400)
    public static void exploringUsesPaperAndStaysPersonal(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerPlayer friend = player(helper);
        ItemStack atlas = atlas(null);
        player.getInventory().setItem(0, atlas);
        player.getInventory().setItem(1, new ItemStack(Items.PAPER, 64));
        ItemStack other = atlas(null);
        friend.getInventory().setItem(0, other);
        helper.succeedWhen(() -> {
            tickBoth(player, friend);
            Survey mine = find(helper, atlas);
            helper.assertTrue(mine != null && mine.chunks() > 20, "nothing drawn yet");
            Survey theirs = find(helper, other);
            helper.assertTrue(theirs != null && !theirs.id.equals(mine.id), "the two share a map");
            int paid = 64 - player.getInventory().countItem(Items.PAPER);
            helper.assertTrue(paid == bear.boundlessatlas.server.Cartographer.paperFor(Math.max(0, mine.pagesOpened - Config.FREE_PAGES.get())), "paid " + paid + " for " + mine.pagesOpened);
            helper.assertTrue(theirs.pagesOpened <= Config.FREE_PAGES.get(), "drew without paper");
            helper.assertTrue(mine.contributors.equals(java.util.Set.of(player.getUUID())), "wrong people");
            int own = mine.dims.values().iterator().next().pages.size();
            helper.assertTrue(own <= mine.pagesOpened, "more pages than paid for");
            player.discard();
            friend.discard();
        });
    }

    /** Mock players have no connection ticking them. */
    private static void tickBoth(ServerPlayer... players) {
        for (ServerPlayer player : players) player.doTick();
    }

    private static Survey find(GameTestHelper helper, ItemStack atlas) {
        UUID id = atlas.get(BoundlessAtlas.SURVEY.get());
        return id == null ? null : store(helper).find(id);
    }

    @GameTest(template = "floor")
    public static void twelveSheetsCoverTheLargestVanillaMap(GameTestHelper helper) {
        helper.assertTrue(bear.boundlessatlas.server.Cartographer.paperFor(64) == 12, "128x128 chunks cost something else");
        helper.assertTrue(bear.boundlessatlas.server.Cartographer.paperFor(1) == 1 && bear.boundlessatlas.server.Cartographer.paperFor(5) == 1
                && bear.boundlessatlas.server.Cartographer.paperFor(6) == 2 && bear.boundlessatlas.server.Cartographer.paperFor(0) == 0, "paper is not spread evenly");
        helper.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 400)
    public static void cuttingMovesAndCopyingCostsPaper(GameTestHelper helper) {
        SurveyStore store = store(helper);
        ServerPlayer player = player(helper);
        Survey survey = drawn(store, new ChunkRect(1000, 1000, 1039, 1007), 44, 5);
        survey.pins.add(new Pin(DIM, 1000 * 16 + 4, 1000 * 16 + 4, 3, "", true));
        ItemStack atlas = atlas(survey);
        player.getInventory().setItem(0, atlas);
        MapActions.cut(new Net.CutArea(DIM, new ChunkRect(1016, 990, 1039, 1020), true), player);
        helper.assertTrue(player.getInventory().countItem(BoundlessAtlas.MAP_SHEET.get()) == 0, "copied without paper");
        player.getInventory().setItem(1, new ItemStack(Items.PAPER, 10));
        MapActions.cut(new Net.CutArea(DIM, new ChunkRect(1016, 990, 1039, 1020), true), player);
        // Chunks 1016 to 1039 touch two or three pages, for which one sheet is enough.
        helper.assertTrue(player.getInventory().countItem(Items.PAPER) == 9, "paper left: " + player.getInventory().countItem(Items.PAPER));
        SheetInfo copy = firstSheet(player);
        helper.assertTrue(copy.rect().equals(new ChunkRect(1016, 1000, 1039, 1007)) && copy.chunks() == 192, "wrong area " + copy);
        player.getInventory().clearOrCountMatchingItems(s -> s.is(BoundlessAtlas.MAP_SHEET.get()), -1, player.inventoryMenu.getCraftSlots());
        MapActions.cut(new Net.CutArea(DIM, new ChunkRect(1000, 1000, 1007, 1007), false), player);
        SheetInfo cut = firstSheet(player);
        helper.succeedWhen(() -> {
            helper.assertTrue(!store.busy(cut.survey()) && !store.busy(copy.survey()), "still drawing");
            helper.assertTrue(store.find(copy.survey()).chunks() == 192, "copy is incomplete");
            helper.assertTrue(store.find(cut.survey()).chunks() == 64, "piece is incomplete");
            helper.assertTrue(survey.chunks() == 320 - 64 && pixel(store, survey, 0, 1000, 1000) == 0 && pixel(store, survey, 0, 1016, 1000) == 44, "atlas is wrong after the cut");
            helper.assertTrue(survey.pins.isEmpty() && store.find(cut.survey()).pins.size() == 1, "the marker did not move along");
            player.discard();
        });
    }

    private static SheetInfo firstSheet(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            SheetInfo sheet = player.getInventory().getItem(i).get(BoundlessAtlas.SHEET.get());
            if (sheet != null) return sheet;
        }
        throw new net.minecraft.gametest.framework.GameTestAssertException("no map piece in the inventory");
    }

    @GameTest(template = "floor", timeoutTicks = 400)
    public static void piecesJoinOnlyWhereTheyFit(GameTestHelper helper) {
        SurveyStore store = store(helper);
        ServerPlayer player = player(helper);
        BlockPos table = new BlockPos(4, 2, 5);
        helper.setBlock(table, BoundlessAtlas.MAP_TABLE.get());
        player.getInventory().setItem(3, sheet(drawn(store, new ChunkRect(0, 0, 3, 3), 40, 5), new ChunkRect(0, 0, 3, 3)));
        player.getInventory().setItem(4, sheet(drawn(store, new ChunkRect(4, 0, 7, 3), 44, 5), new ChunkRect(4, 0, 7, 3)));
        player.getInventory().setItem(5, sheet(drawn(store, new ChunkRect(8, 4, 9, 9), 48, 5), new ChunkRect(8, 4, 9, 9)));
        BlockPos at = helper.absolutePos(table);
        // The third piece only touches a corner.
        MapActions.join(new Net.JoinPieces(at, List.of(3, 4, 5)), player);
        MapActions.join(new Net.JoinPieces(at, List.of(3, 3)), player);
        MapActions.join(new Net.JoinPieces(at.above(40), List.of(3, 4)), player);
        MapActions.join(new Net.JoinPieces(at, List.of(3, 4000)), player);
        helper.assertTrue(player.getInventory().countItem(BoundlessAtlas.MAP_SHEET.get()) == 3, "joined something that does not fit");
        MapActions.join(new Net.JoinPieces(at, List.of(3, 4)), player);
        helper.assertTrue(player.getInventory().countItem(BoundlessAtlas.MAP_SHEET.get()) == 2, "did not join");
        SheetInfo whole = firstSheet(player);
        helper.assertTrue(whole.rect().equals(new ChunkRect(0, 0, 7, 3)) && whole.chunks() == 32, "wrong result " + whole);
        helper.succeedWhen(() -> {
            helper.assertTrue(store.find(whole.survey()).chunks() == 32, "not drawn yet");
            helper.assertTrue(pixel(store, store.find(whole.survey()), 0, 6, 1) == 44, "wrong picture");
            player.discard();
        });
    }

    @GameTest(template = "floor", timeoutTicks = 400)
    public static void pastingFillsTheAtlas(GameTestHelper helper) {
        SurveyStore store = store(helper);
        ServerPlayer player = player(helper);
        Survey mine = drawn(store, new ChunkRect(0, 0, 1, 1), 40, 5);
        player.getInventory().setItem(1, atlas(mine));
        player.getInventory().selected = 0;
        ChunkRect area = new ChunkRect(500, 500, 503, 503);
        player.setItemInHand(InteractionHand.MAIN_HAND, sheet(drawn(store, area, 52, 5), area));
        helper.assertTrue(MapActions.paste(player) && player.getMainHandItem().isEmpty(), "not pasted");
        helper.succeedWhen(() -> {
            helper.assertTrue(mine.chunks() == 20 && pixel(store, mine, 0, 501, 501) == 52, "not in the atlas yet");
            player.discard();
        });
    }

    @GameTest(template = "floor", timeoutTicks = 400)
    public static void cartographyTableGivesTwoSeparateFullAtlases(GameTestHelper helper) {
        SurveyStore store = store(helper);
        ServerPlayer player = player(helper);
        Survey a = drawn(store, new ChunkRect(0, 0, 1, 1), 40, 5);
        Survey b = drawn(store, new ChunkRect(100, 0, 101, 1), 44, 5);
        BlockPos table = new BlockPos(4, 2, 5);
        helper.setBlock(table, Blocks.CARTOGRAPHY_TABLE);
        CartographyTableMenu menu = new CartographyTableMenu(7, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(table)));
        player.containerMenu = menu;
        menu.getSlot(0).set(atlas(a));
        menu.getSlot(1).set(atlas(b));
        helper.runAfterDelay(2, () -> {
            tickBoth(player);
            helper.assertTrue(menu.getSlot(2).getItem().getCount() == 2, "the table offers " + menu.getSlot(2).getItem());
            menu.quickMoveStack(player, 2);
            player.containerMenu = player.inventoryMenu;
        });
        helper.runAfterDelay(4, () -> helper.succeedWhen(() -> {
            tickBoth(player);
            Survey[] results = java.util.stream.IntStream.range(0, player.getInventory().getContainerSize()).mapToObj(i -> player.getInventory().getItem(i))
                    .filter(s -> s.is(MapAtlasesMod.MAP_ATLAS.get())).map(s -> find(helper, s)).toArray(Survey[]::new);
            helper.assertTrue(results.length == 2, results.length + " atlases");
            for (Survey result : results) {
                helper.assertTrue(result != null && result != a && result != b, "an atlas shares a map");
                helper.assertTrue(pixel(store, result, 0, 0, 0) == 40 && pixel(store, result, 0, 100, 0) == 44, "an atlas lacks a part");
            }
            helper.assertTrue(results[0] != results[1], "the atlases share a map");
            player.discard();
        }));
    }

    @GameTest(template = "floor")
    public static void blankMapsInTheAtlasCountAsPaper(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack atlas = atlas(null);
        MapAtlasItem.getEmptyMaps(atlas).addAndAssign(atlas, MapType.VANILLA, 2);
        player.getInventory().setItem(0, atlas);
        player.getInventory().setItem(1, new ItemStack(Items.PAPER, 2));
        helper.assertTrue(!bear.boundlessatlas.server.Cartographer.payPaper(player, atlas, 5), "paid with too little");
        helper.assertTrue(MapAtlasItem.getEmptyMaps(atlas).getCount(MapType.VANILLA) == 2 && player.getInventory().countItem(Items.PAPER) == 2, "took something anyway");
        helper.assertTrue(bear.boundlessatlas.server.Cartographer.payPaper(player, atlas, 3), "could not pay");
        helper.assertTrue(MapAtlasItem.getEmptyMaps(atlas).getCount(MapType.VANILLA) == 0 && player.getInventory().countItem(Items.PAPER) == 1, "took the wrong amount");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "floor")
    public static void wallMapsGrowAndGiveThePieceBack(GameTestHelper helper) {
        SurveyStore store = store(helper);
        ServerPlayer player = player(helper);
        for (int x = 0; x < 9; x++) for (int y = 1; y < 7; y++) helper.setBlock(new BlockPos(x, y, 0), Blocks.STONE);
        ChunkRect area = new ChunkRect(0, 0, 7, 3);
        ItemStack piece = sheet(drawn(store, area, 40, 5), area);
        player.setItemInHand(InteractionHand.MAIN_HAND, piece);
        BlockPos wall = helper.absolutePos(new BlockPos(4, 3, 0));
        Direction side = helper.getTestRotation().rotate(Direction.SOUTH);
        piece.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(wall), side, wall, false)));
        helper.assertTrue(player.getMainHandItem().isEmpty(), "piece still in hand");
        WallMap map = helper.getEntities(BoundlessAtlas.WALL_MAP.get()).getFirst();
        helper.assertTrue(map.blocksWide() == 3 && map.blocksHigh() == 2, map.blocksWide() + "x" + map.blocksHigh());
        int before = map.blocksWide();
        map.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(map.blocksWide() > before && map.survives(), "did not grow");
        map.hurt(helper.getLevel().damageSources().playerAttack(player), 1);
        ItemEntity dropped = helper.getEntities(net.minecraft.world.entity.EntityType.ITEM).stream()
                .filter(e -> e.getItem().has(BoundlessAtlas.SHEET.get())).findFirst().orElse(null);
        helper.assertTrue(dropped != null && map.isRemoved(), "piece was lost");
        player.discard();
        helper.succeed();
    }

    /** Map Atlases would crash or open its own screen here if our hook were missing. */
    @GameTest(template = "floor", timeoutTicks = 400)
    public static void cavesHaveAMapOfTheirOwn(GameTestHelper helper) {
        SurveyStore store = store(helper);
        ServerPlayer player = player(helper);
        ItemStack atlas = atlas(null);
        player.getInventory().setItem(0, atlas);
        player.getInventory().setItem(1, new ItemStack(Items.PAPER, 8));
        BlockPos room = helper.absolutePos(new BlockPos(4, 3, 4));
        for (BlockPos pos : BlockPos.betweenClosed(room.offset(-3, -2, -3), room.offset(3, 8, 3))) {
            boolean wall = pos.getY() == room.getY() - 2 || pos.getY() > room.getY() + 2 || Math.abs(pos.getX() - room.getX()) == 3 || Math.abs(pos.getZ() - room.getZ()) == 3;
            helper.getLevel().setBlockAndUpdate(pos, (wall ? Blocks.STONE : Blocks.AIR).defaultBlockState());
        }
        helper.runAfterDelay(40, () -> {
            player.moveTo(Vec3.atBottomCenterOf(room.below()));
            for (int i = 0; i < 100; i++) {
                player.tickCount++;
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
            }
            Survey survey = store.find(id(atlas));
            ChunkShot shot = store.shot(survey, Layers.cave(DIM), room.getX() >> 4, room.getZ() >> 4);
            helper.assertTrue(shot != null, "no cave map");
            helper.assertTrue(shot.colors()[(room.getZ() & 15) << 4 | room.getX() & 15] != 0, "the floor of the cave is missing");
            Pin pin = new Pin(DIM, room.getX(), room.getZ(), 17, "", true);
            MapActions.editPin(new Net.EditPin(pin, false), player);
            helper.assertTrue(survey.pins.contains(pin), "cannot mark a place in a cave");
            helper.succeed();
        });
    }

    @GameTest(template = "floor")
    public static void deathsAreKeptAndCanBeForgotten(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (int i = 0; i < 2; i++) {
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(player, player.damageSources().lava()));
        }
        var deaths = player.getData(BoundlessAtlas.DEATHS);
        helper.assertTrue(deaths.size() == 2 && deaths.getLast().pos().equals(player.blockPosition()), "deaths " + deaths);
        bear.boundlessatlas.server.Deaths.forget(new Net.ForgetDeath(deaths.getLast().time()), player);
        helper.assertTrue(player.getData(BoundlessAtlas.DEATHS).size() < 2, "still there");
        helper.succeed();
    }

    @GameTest(template = "floor")
    public static void markersOfOlderWorldsShine(GameTestHelper helper) {
        Pin pin = new Pin(DIM, 3, -4, 18, "x", true);
        var tag = pin.save();
        helper.assertTrue(Pin.load(tag).equals(pin) && !tag.contains("quiet"), "a marker changed");
        Pin quiet = new Pin(DIM, 3, -4, 18, "x", false);
        helper.assertTrue(Pin.load(quiet.save()).equals(quiet), "a quiet marker changed");
        helper.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 400)
    public static void vanillaMapsAreCopiedWithTheirPlaces(GameTestHelper helper) {
        SurveyStore store = store(helper);
        ServerPlayer player = player(helper);
        Survey survey = store.create();
        survey.contributors.add(player.getUUID());
        ItemStack atlas = atlas(survey);
        player.getInventory().setItem(1, atlas);
        player.setShiftKeyDown(true);
        // As far out as it goes: a map of 2048 blocks, with a corner already explored.
        ItemStack map = MapItem.create(helper.getLevel(), 100_000, 100_000, (byte) 4, true, true);
        MapItemSavedData data = MapItem.getSavedData(map, helper.getLevel());
        Arrays.fill(data.colors, (byte) 41);
        data.setColor(0, 0, (byte) 0);
        int left = data.centerX - 1024;
        int top = data.centerZ - 1024;
        store.put(survey, DIM, left + 160 >> 4, top >> 4, shot(77, 50));
        MapItemSavedData.addTargetDecoration(map, new BlockPos(100_123, 64, 99_877), "+", MapDecorationTypes.SWAMP_HUT);
        var type = BuiltInRegistries.DATA_COMPONENT_TYPE.entrySet().stream().filter(e -> e.getKey().location().getNamespace().equals("moonlight") && e.getKey().location().getPath().contains("decoration")).findFirst();
        if (type.isPresent()) addShipwreck(helper, map, type.get().getValue());
        data.tickCarriedBy(player, map);
        player.setItemInHand(InteractionHand.MAIN_HAND, map);
        long start = System.nanoTime();
        CommonHooks.onItemRightClick(player, InteractionHand.MAIN_HAND);
        BoundlessAtlas.LOGGER.info("TEST copying a map took {} ms, moonlight {}, pins {}", (System.nanoTime() - start) / 1_000_000, type.map(e -> e.getKey().location()), survey.pins);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the map is still there");
        helper.assertTrue(survey.pins.stream().filter(p -> p.art().equals("minecraft:swamp_hut")).toList().equals(List.of(Pin.art(DIM, 100_123, 99_877, ResourceLocation.withDefaultNamespace("swamp_hut"), "", true))),
                "the hut: " + survey.pins);
        helper.assertTrue(type.isEmpty() || survey.pins.stream().anyMatch(p -> p.art().equals("supplementaries:shipwreck") && p.x() == 100_300), "the wreck: " + survey.pins);
        helper.assertTrue(store.shot(survey, DIM, left + 160 >> 4, top >> 4).colors()[0] == 77, "drew over what was explored");
        helper.assertTrue(store.shot(survey, DIM, 100_000 >> 4, 100_000 >> 4).colors()[5] == 41 && store.stamp(survey, DIM, left >> 4, top >> 4) == 0, "wrong land");
        for (Pin pin : survey.pins) helper.assertTrue(Pin.load(pin.save()).equals(pin) && pin.valid(), "a marker changed");
        helper.succeed();
    }

    private static <T> void addShipwreck(GameTestHelper helper, ItemStack map, DataComponentType<T> type) {
        CompoundTag marker = new CompoundTag();
        marker.putString("type", "supplementaries:shipwreck");
        marker.putIntArray("pos", new int[]{100_300, 40, 100_300});
        CompoundTag all = new CompoundTag();
        all.put("wreck", marker);
        map.set(type, type.codecOrThrow().parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), all).getOrThrow());
    }

    @GameTest(template = "floor", timeoutTicks = 400)
    public static void mapsStoredInTheAtlasAreCopiedOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Survey survey = store(helper).create();
        ItemStack atlas = atlas(survey);
        ItemStack map = MapItem.create(helper.getLevel(), 200_000, 200_000, (byte) 0, true, false);
        Arrays.fill(MapItem.getSavedData(map, helper.getLevel()).colors, (byte) 41);
        MapAtlasItem.getMaps(atlas, helper.getLevel()).addAndAssign(atlas, helper.getLevel(), MapType.VANILLA, map.get(DataComponents.MAP_ID));
        player.getInventory().setItem(0, atlas);
        for (int i = 0; i < 100; i++) {
            player.tickCount++;
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        }
        helper.assertTrue(store(helper).stamp(survey, DIM, 200_000 >> 4, 200_000 >> 4) == 1, "not copied");
        helper.succeed();
    }

    @GameTest(template = "floor")
    public static void openingGivesTheAtlasAMap(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack atlas = new ItemStack(MapAtlasesMod.MAP_ATLAS.get(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, atlas);
        atlas.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().getCount() == 1 && find(helper, player.getMainHandItem()) != null, "atlas has no map of its own");
        helper.assertTrue(player.getInventory().countItem(MapAtlasesMod.MAP_ATLAS.get()) == 3, "atlases went missing");
        player.discard();
        helper.succeed();
    }
}
