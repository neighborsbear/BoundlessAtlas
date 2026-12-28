package bear.boundlessatlas.server;

import bear.boundlessatlas.survey.ChunkShot;
import bear.boundlessatlas.survey.Kinds;
import bear.boundlessatlas.survey.Pin;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.mehvahdjukaar.moonlight.api.map.ExpandedMapData;
import net.mehvahdjukaar.moonlight.api.map.MLMapDecorationsComponent;
import net.mehvahdjukaar.moonlight.api.map.decoration.MLMapMarker;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapBanner;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.utils.AtlasMap;
import pepjebs.mapatlases.utils.MapType;

/** Copies filled maps of the vanilla kind, treasure maps and the like included, into an atlas. */
public final class VanillaMaps {
    /** Older than anything seen with one's own eyes, so exploring always draws over it. */
    private static final int STAMP = 1;
    private static final int SIZE = 128;
    /** These say where someone is right now. */
    private static final Set<Holder<MapDecorationType>> MOVING = Set.of(MapDecorationTypes.PLAYER, MapDecorationTypes.PLAYER_OFF_MAP,
            MapDecorationTypes.PLAYER_OFF_LIMITS, MapDecorationTypes.FRAME);

    private VanillaMaps() {
    }

    public static boolean isFilledMap(ItemStack stack) {
        return stack.getItem() instanceof MapItem && stack.has(DataComponents.MAP_ID);
    }

    /** Uses up one map to add what it shows to the atlas at hand. */
    public static void paste(ServerPlayer player, ItemStack stack) {
        Survey survey = MapActions.carried(player);
        MapItemSavedData data = MapItem.getSavedData(stack, player.level());
        if (survey == null || data == null) return;
        int pins = copy(player, survey, data, stack);
        stack.consume(1, player);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
        player.displayClientMessage(Component.translatable("message.boundless_atlas.map_copied", pins), true);
    }

    /** Maps that were put into the atlas the way Map Atlases does it are copied too, one each time and each only once. */
    static void copyStored(ServerPlayer player, ItemStack atlas, Survey survey) {
        for (AtlasMap map : MapAtlasItem.getMaps(atlas, player.level()).getAllFound()) {
            if (map.type != MapType.VANILLA || !survey.copiedMaps.add(map.id.id())) continue;
            copy(player, survey, map.data, ItemStack.EMPTY);
            survey.changed();
            return;
        }
    }

    /** Returns how many places were marked. */
    private static int copy(ServerPlayer player, Survey survey, MapItemSavedData data, ItemStack stack) {
        ResourceLocation dim = data.dimension.location();
        ServerLevel level = player.server.getLevel(data.dimension);
        SurveyStore store = SurveyStore.get(player.server);
        int left = data.centerX - (SIZE / 2 << data.scale);
        int top = data.centerZ - (SIZE / 2 << data.scale);
        int chunks = SIZE << data.scale >> 4;
        for (int cz = top >> 4; cz < (top >> 4) + chunks; cz++) {
            for (int cx = left >> 4; cx < (left >> 4) + chunks; cx++) {
                int stamp = store.stamp(survey, dim, cx, cz);
                if (stamp > STAMP) continue;
                ChunkShot before = stamp == 0 ? null : store.shot(survey, dim, cx, cz);
                ChunkShot shot = shot(data, level, left, top, cx, cz, before);
                if (shot != null) store.put(survey, dim, cx, cz, shot);
            }
        }
        survey.dim(dim);
        int marked = 0;
        for (Pin pin : places(data, stack, dim)) {
            // The map's own picture of a place is less exact than the item's, so the same thing may come twice.
            int near = 2 << data.scale;
            if (survey.pins.size() >= MapActions.MAX_PINS || survey.pins.stream().anyMatch(p -> p.dim().equals(pin.dim()) && p.style() == pin.style() && p.art().equals(pin.art())
                    && Math.abs(p.x() - pin.x()) <= near && Math.abs(p.z() - pin.z()) <= near)) continue;
            survey.pins.add(pin);
            marked++;
        }
        survey.changed();
        SurveySync.redrawn(player.server, survey.id);
        return marked;
    }

    /** Null if the map is blank there or shows nothing new. */
    @Nullable
    private static ChunkShot shot(MapItemSavedData data, @Nullable ServerLevel level, int left, int top, int cx, int cz, @Nullable ChunkShot before) {
        byte[] colors = before == null ? new byte[256] : before.colors().clone();
        // An outline of unexplored land is worth less than what another map really saw.
        boolean outline = data.isExplorationMap();
        boolean changed = false;
        int water = 0;
        for (int i = 0; i < 256; i++) {
            int px = (cx * 16 + (i & 15) - left) >> data.scale;
            int pz = (cz * 16 + (i >> 4) - top) >> data.scale;
            byte color = data.colors[pz * SIZE + px];
            // The first four stand for nothing.
            if ((color & 0xFF) < 4) continue;
            if (MapColor.byId((color & 0xFF) >> 2) == MapColor.WATER) water++;
            if (colors[i] == color || outline && colors[i] != 0) continue;
            colors[i] = color;
            changed = true;
        }
        if (!changed) return null;
        return new ChunkShot(colors, STAMP, water > 128 ? Kinds.WATER : kind(level, cx, cz), ChunkShot.NO_ELEVATION);
    }

    /** Asked of the world generator, so that nothing has to be loaded. */
    private static String kind(@Nullable ServerLevel level, int cx, int cz) {
        if (level == null) return Kinds.EMPTY;
        Holder<Biome> biome = level.getUncachedNoiseBiome(QuartPos.fromBlock(cx * 16 + 8), QuartPos.fromBlock(level.getSeaLevel()), QuartPos.fromBlock(cz * 16 + 8));
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)) return Kinds.WATER;
        return biome.unwrapKey().map(ResourceKey::location).map(ResourceLocation::toString).orElse(Kinds.EMPTY);
    }

    private static List<Pin> places(MapItemSavedData data, ItemStack stack, ResourceLocation dim) {
        List<Pin> pins = new ArrayList<>();
        Component given = stack.get(DataComponents.CUSTOM_NAME);
        String title = given == null ? "" : cut(given.getString());
        for (MapDecorations.Entry entry : stack.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY).decorations().values()) {
            pins.add(Pin.art(dim, (int) Math.floor(entry.x()), (int) Math.floor(entry.z()), entry.type().value().assetId(), title, true));
        }
        for (TypedDataComponent<?> component : stack.getComponents()) {
            if (component.value() instanceof MLMapDecorationsComponent ours) markers(pins, ours.decorations(), dim, title, true);
        }
        for (MapBanner banner : data.getBanners()) {
            pins.add(new Pin(dim, banner.pos().getX(), banner.pos().getZ(), banner.color().getId(), cut(banner.name().map(Component::getString).orElse("")), true));
        }
        for (MapDecoration decoration : data.getDecorations()) {
            ResourceLocation art = decoration.type().value().assetId();
            if (MOVING.contains(decoration.type()) || art.getPath().endsWith("_banner")) continue;
            pins.add(Pin.art(dim, data.centerX + ((decoration.x() << data.scale) >> 1), data.centerZ + ((decoration.y() << data.scale) >> 1), art,
                    cut(decoration.name().map(Component::getString).orElse("")), decoration.type().value().explorationMapElement()));
        }
        if ((Object) data instanceof ExpandedMapData expanded) markers(pins, expanded.ml$getCustomMarkers(), dim, "", false);
        return pins;
    }

    /** Kinds of places other mods add through Moonlight, such as the structures of Supplementaries' adventurer maps. */
    private static void markers(List<Pin> pins, Map<String, MLMapMarker<?>> markers, ResourceLocation dim, String title, boolean beacon) {
        for (MLMapMarker<?> marker : markers.values()) {
            String name = title.isEmpty() ? cut(marker.getDisplayName().map(Component::getString).orElse("")) : title;
            marker.getType().unwrapKey().ifPresent(key -> pins.add(Pin.art(dim, marker.getPos().getX(), marker.getPos().getZ(), key.location(), name, beacon)));
        }
    }

    private static String cut(String name) {
        return name.substring(0, Math.min(name.length(), Pin.MAX_NAME));
    }
}
