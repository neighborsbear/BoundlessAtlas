package bear.boundlessatlas.server;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.net.TileWire;
import bear.boundlessatlas.survey.Geo;
import bear.boundlessatlas.survey.Tile;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import pepjebs.mapatlases.utils.AtlasLookup;

/** Sends each player the parts of maps they look at. */
public final class SurveySync {
    private static final int TILES_PER_TICK = 4;
    private static final int MAX_WAITING = 512;
    private static final Map<UUID, Watcher> WATCHERS = new HashMap<>();

    private record Wanted(UUID survey, Net.TileRef tile) {
    }

    private static final class Watcher {
        final Deque<Wanted> wanted = new ArrayDeque<>();
        UUID survey;
        int revision;
    }

    private SurveySync() {
    }

    static void forget(ServerPlayer player) {
        WATCHERS.remove(player.getUUID());
    }

    static void clear() {
        WATCHERS.clear();
    }

    private static Watcher watcher(ServerPlayer player) {
        return WATCHERS.computeIfAbsent(player.getUUID(), u -> new Watcher());
    }

    public static void request(Net.RequestTiles request, ServerPlayer player) {
        Watcher watcher = watcher(player);
        if (request.tiles().size() > Net.MAX_REQUESTS) return;
        for (Net.TileRef tile : request.tiles()) {
            if (tile.level() < Net.KINDS_LEVEL || tile.level() > Geo.MAX_LEVEL) continue;
            if (watcher.wanted.size() >= MAX_WAITING) return;
            watcher.wanted.add(new Wanted(request.survey(), tile));
        }
    }

    static void tick(ServerPlayer player) {
        Watcher watcher = watcher(player);
        for (int i = 0; i < TILES_PER_TICK && !watcher.wanted.isEmpty(); i++) sendTile(player, watcher.wanted.poll());
        if ((player.serverLevel().getGameTime() + player.getId()) % 10 != 0) return;
        ItemStack atlas = AtlasLookup.getAtlasFromPlayerByConfig(player);
        UUID id = atlas.get(BoundlessAtlas.SURVEY.get());
        if (id == null) return;
        Survey survey = SurveyStore.get(player.server).find(id);
        if (survey == null || id.equals(watcher.survey) && watcher.revision == survey.revision()) return;
        watcher.survey = id;
        watcher.revision = survey.revision();
        sendMeta(player, survey);
    }

    private static void sendTile(ServerPlayer player, Wanted wanted) {
        SurveyStore store = SurveyStore.get(player.server);
        Survey survey = store.find(wanted.survey);
        Net.TileRef ref = wanted.tile;
        boolean kinds = ref.level() == Net.KINDS_LEVEL;
        Tile tile = survey == null || !survey.dims.containsKey(ref.dim()) ? null
                : store.tile(survey, ref.dim(), kinds ? 0 : ref.level(), ref.x(), ref.z(), false);
        if (tile == null) {
            send(player, new Net.TileData(wanted.survey, ref, new byte[0]));
        } else if (kinds) {
            send(player, new Net.TileData(wanted.survey, ref, TileWire.kinds(tile)));
        } else {
            byte[] pixels = tile.pixels.clone();
            Util.backgroundExecutor().execute(() -> send(player, new Net.TileData(wanted.survey, ref, TileWire.picture(pixels))));
        }
    }

    public static void sendMeta(ServerPlayer player, Survey survey) {
        List<Net.DimEntry> dims = new ArrayList<>();
        survey.dims.forEach((dim, data) -> {
            if (data.chunks > 0) dims.add(new Net.DimEntry(dim, data.bounds(), data.chunks));
        });
        send(player, new Net.SurveyMeta(survey.id, survey.contributors.size(), dims, List.copyOf(survey.pins)));
    }

    static void drawn(ServerPlayer player, Survey survey, ResourceLocation dim, List<Net.ChunkEntry> chunks) {
        send(player, new Net.ChunksDrawn(survey.id, dim, chunks));
    }

    static void redrawn(MinecraftServer server, UUID survey) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) send(player, new Net.Redrawn(survey));
    }

    static void send(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
}
