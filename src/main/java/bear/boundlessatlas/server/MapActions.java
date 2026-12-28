package bear.boundlessatlas.server;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.survey.ChunkRect;
import bear.boundlessatlas.survey.Geo;
import bear.boundlessatlas.survey.Layers;
import bear.boundlessatlas.survey.Pin;
import bear.boundlessatlas.survey.SheetInfo;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.utils.AtlasLookup;

/** What players do to maps. Everything a client asks for is checked here. */
public final class MapActions {
    /** Longest side of one cut, in chunks. Larger areas are cut in several pieces. */
    public static final int MAX_CUT = 256;
    static final int MAX_PINS = 512;

    private MapActions() {
    }

    public static void open(ServerPlayer player, ItemStack atlas, Optional<BlockPos> lectern) {
        Survey survey = Cartographer.survey(player, atlas);
        if (survey == null) {
            player.displayClientMessage(Component.translatable("message.boundless_atlas.unreadable"), true);
            return;
        }
        show(player, survey, lectern.isPresent() ? Net.View.LECTERN : Net.View.ATLAS, player.serverLevel().dimension().location());
    }

    public static void openSheet(ServerPlayer player, SheetInfo sheet) {
        Survey survey = SurveyStore.get(player.server).find(sheet.survey());
        if (survey == null) player.displayClientMessage(Component.translatable("message.boundless_atlas.unreadable"), true);
        else show(player, survey, Net.View.SHEET, sheet.dim());
    }

    private static void show(ServerPlayer player, Survey survey, Net.View view, ResourceLocation dim) {
        SurveySync.sendMeta(player, survey);
        SurveySync.send(player, new Net.OpenMap(survey.id, view, dim));
    }

    @Nullable
    static Survey carried(ServerPlayer player) {
        ItemStack atlas = AtlasLookup.getAtlasFromPlayerByConfig(player);
        return atlas.isEmpty() || player.isSpectator() ? null : Cartographer.survey(player, atlas);
    }

    public static void cut(Net.CutArea request, ServerPlayer player) {
        Survey survey = carried(player);
        if (survey == null) return;
        ChunkRect asked = request.rect();
        if (asked.minX() > asked.maxX() || asked.minZ() > asked.maxZ()) return;
        if ((long) asked.maxX() - asked.minX() >= MAX_CUT || (long) asked.maxZ() - asked.minZ() >= MAX_CUT) {
            say(player, "too_large", MAX_CUT);
            return;
        }
        SurveyStore store = SurveyStore.get(player.server);
        ChunkRect rect = null;
        LongOpenHashSet pages = new LongOpenHashSet();
        int chunks = 0;
        for (int cz = asked.minZ(); cz <= asked.maxZ(); cz++) {
            for (int cx = asked.minX(); cx <= asked.maxX(); cx++) {
                if (store.stamp(survey, request.dim(), cx, cz) == 0) continue;
                ChunkRect here = new ChunkRect(cx, cz, cx, cz);
                rect = rect == null ? here : rect.union(here);
                pages.add(Survey.page(cx, cz));
                chunks++;
            }
        }
        if (rect == null) {
            say(player, "nothing_there");
            return;
        }
        if (request.copy()) {
            int cost = pages.size() * Config.PAPER_PER_PAGE.get();
            if (!Cartographer.payPaper(player, AtlasLookup.getAtlasFromPlayerByConfig(player), cost)) {
                say(player, "copy_needs_paper", cost);
                return;
            }
        }
        Survey sheet = store.create();
        sheet.contributors.addAll(survey.contributors);
        store.transfer(new Transfer(survey.id, sheet.id, request.dim(), rect, !request.copy(), null));
        give(player, new SheetInfo(sheet.id, request.dim(), rect, chunks));
        player.level().playSound(null, player.blockPosition(), request.copy() ? SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT : SoundEvents.SHEEP_SHEAR,
                SoundSource.PLAYERS, 0.8f, 1f);
        say(player, request.copy() ? "copied" : "cut", chunks);
    }

    private static void give(ServerPlayer player, SheetInfo info) {
        ItemStack stack = new ItemStack(BoundlessAtlas.MAP_SHEET.get());
        stack.set(BoundlessAtlas.SHEET.get(), info);
        player.getInventory().placeItemBackInInventory(stack);
    }

    public static void editPin(Net.EditPin request, ServerPlayer player) {
        edit(player, request.pin(), request.remove());
    }

    /** False if there is no atlas at hand. */
    static boolean edit(ServerPlayer player, Pin pin, boolean remove) {
        Survey survey = carried(player);
        if (survey == null) return false;
        if (remove) {
            if (survey.pins.remove(pin)) survey.changed();
        } else if (pin.valid() && survey.pins.size() < MAX_PINS && !survey.pins.contains(pin)
                && survey.dims.keySet().stream().anyMatch(d -> Layers.base(d).equals(pin.dim()))) {
            survey.pins.add(pin);
            survey.changed();
        }
        return true;
    }

    public static void share(Net.SharePin request, ServerPlayer player) {
        Pin pin = request.pin();
        Survey survey = carried(player);
        if (survey == null || !pin.valid() || !survey.pins.contains(pin)) return;
        Component name = pin.name().isEmpty() ? Component.translatable("screen.boundless_atlas.pin") : Component.literal(pin.name());
        Component link = ComponentUtils.wrapInSquareBrackets(Component.empty().append(name).append(" X " + pin.x() + " Z " + pin.z()))
                .withStyle(s -> s.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, MarkCommand.line(pin)))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("message.boundless_atlas.take_pin"))));
        player.server.getPlayerList().broadcastSystemMessage(Component.translatable("message.boundless_atlas.shared", player.getDisplayName(), link), false);
    }

    public static void travel(Net.Travel request, ServerPlayer player) {
        if (!player.hasPermissions(2)) return;
        ServerLevel level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, Layers.base(request.dim())));
        BlockPos at = new BlockPos(request.x(), 0, request.z());
        if (level == null || !level.getWorldBorder().isWithinBounds(at)) return;
        level.getChunk(at);
        int y = request.y().orElseGet(() -> {
            if (!level.dimensionType().hasCeiling()) return level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
            for (int floor = level.getMinBuildHeight() + level.getLogicalHeight() - 8; floor > level.getMinBuildHeight(); floor--) {
                BlockPos feet = at.atY(floor);
                if (level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above()) && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) return floor;
            }
            return level.getSeaLevel();
        });
        player.teleportTo(level, at.getX() + 0.5, y, at.getZ() + 0.5, player.getYRot(), player.getXRot());
    }

    /** Draws the sheet in either hand into the atlas in use. The sheet is used up. */
    public static boolean paste(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            SheetInfo sheet = stack.get(BoundlessAtlas.SHEET.get());
            if (sheet == null) continue;
            Survey survey = carried(player);
            if (survey == null) {
                say(player, "no_atlas");
                return false;
            }
            SurveyStore store = SurveyStore.get(player.server);
            if (store.find(sheet.survey()) == null) {
                say(player, "unreadable");
                return false;
            }
            store.transfer(new Transfer(sheet.survey(), survey.id, null, null, false, player.getUUID()));
            stack.shrink(1);
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
            say(player, "pasted", sheet.chunks());
            return true;
        }
        return false;
    }

    public static void join(Net.JoinPieces request, ServerPlayer player) {
        List<Integer> slots = request.slots();
        if (slots.size() < 2 || slots.size() > Net.MAX_PIECES || new HashSet<>(slots).size() != slots.size()) return;
        if (!player.canInteractWithBlock(request.table(), 4) || !player.level().getBlockState(request.table()).is(BoundlessAtlas.MAP_TABLE.get())) return;
        SurveyStore store = SurveyStore.get(player.server);
        List<SheetInfo> pieces = new ArrayList<>();
        for (int slot : slots) {
            if (slot < 0 || slot >= player.getInventory().getContainerSize()) return;
            SheetInfo sheet = player.getInventory().getItem(slot).get(BoundlessAtlas.SHEET.get());
            if (sheet == null || store.find(sheet.survey()) == null) return;
            if (!pieces.isEmpty() && !pieces.getFirst().dim().equals(sheet.dim())) return;
            pieces.add(sheet);
        }
        if (!connected(pieces)) return;
        ChunkRect rect = pieces.getFirst().rect();
        for (SheetInfo piece : pieces) rect = rect.union(piece.rect());
        Survey whole = store.create();
        int chunks = countUnion(store, pieces);
        for (SheetInfo piece : pieces) store.transfer(new Transfer(piece.survey(), whole.id, null, null, false, player.getUUID()));
        for (int slot : slots) player.getInventory().getItem(slot).shrink(1);
        give(player, new SheetInfo(whole.id, pieces.getFirst().dim(), rect, chunks));
        player.level().playSound(null, request.table(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1f, 1f);
    }

    static boolean connected(List<SheetInfo> pieces) {
        List<SheetInfo> left = new ArrayList<>(pieces);
        Deque<SheetInfo> open = new ArrayDeque<>();
        open.add(left.removeFirst());
        while (!open.isEmpty()) {
            SheetInfo piece = open.poll();
            left.removeIf(other -> piece.rect().joins(other.rect()) && open.add(other));
        }
        return left.isEmpty();
    }

    private static int countUnion(SurveyStore store, List<SheetInfo> pieces) {
        int sum = 0;
        for (SheetInfo piece : pieces) sum += piece.chunks();
        for (SheetInfo piece : pieces) if (store.busy(piece.survey())) return sum;
        LongOpenHashSet seen = new LongOpenHashSet();
        for (SheetInfo piece : pieces) {
            Survey survey = store.find(piece.survey());
            Survey.Dim dim = survey == null ? null : survey.dims.get(piece.dim());
            if (dim == null) continue;
            for (long region : dim.regions.keySet()) {
                for (int i = 0; i < Geo.REGION * Geo.REGION; i++) {
                    int cx = ChunkPos.getX(region) * Geo.REGION + i % Geo.REGION;
                    int cz = ChunkPos.getZ(region) * Geo.REGION + i / Geo.REGION;
                    if (store.stamp(survey, piece.dim(), cx, cz) != 0) seen.add(ChunkPos.asLong(cx, cz));
                }
            }
        }
        return seen.size();
    }

    private static void say(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("message.boundless_atlas." + key, args), true);
    }
}
