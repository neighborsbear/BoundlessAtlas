package bear.boundlessatlas.server;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.survey.Layers;
import bear.boundlessatlas.survey.Pin;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import pepjebs.mapatlases.utils.AtlasLookup;

/** Maps drawn by different people, laid together, hint at somewhere none of them has been. */
final class Rumours {
    private static final TagKey<Structure> PLACES = TagKey.create(Registries.STRUCTURE, BoundlessAtlas.id("rumours"));
    private static final int PAGES_PER_RUMOUR = 6;
    private static final int INTERVAL_TICKS = 200;
    private static final int MAX_TRIES = 5;
    private static final int SEARCH_CHUNKS = 24;
    private static final int BLUR = 64;
    /** Maps with credit left, and how often looking for something failed in a row. */
    private static final Map<UUID, Integer> WAITING = new LinkedHashMap<>();

    private Rumours() {
    }

    static void consider(UUID survey) {
        WAITING.putIfAbsent(survey, 0);
    }

    static void clear() {
        WAITING.clear();
    }

    static void tick(MinecraftServer server) {
        if (WAITING.isEmpty() || server.getTickCount() % INTERVAL_TICKS != 0) return;
        UUID id = WAITING.keySet().iterator().next();
        int tries = WAITING.remove(id);
        Survey survey = SurveyStore.get(server).find(id);
        if (survey == null || survey.credit < PAGES_PER_RUMOUR) return;
        boolean found = search(server, survey);
        if (found || tries + 1 >= MAX_TRIES) {
            survey.credit -= PAGES_PER_RUMOUR;
            survey.changed();
            tries = -1;
        }
        // Goes to the back, so several maps take turns.
        if (survey.credit >= PAGES_PER_RUMOUR) WAITING.put(id, tries + 1);
        if (found) announce(server, survey);
    }

    private static boolean search(MinecraftServer server, Survey survey) {
        RandomSource random = server.overworld().getRandom();
        ResourceLocation dimId = null;
        int pick = random.nextInt(Math.max(1, survey.chunks()));
        for (Map.Entry<ResourceLocation, Survey.Dim> entry : survey.dims.entrySet()) {
            if (entry.getValue().chunks == 0 || Layers.isCave(entry.getKey())) continue;
            dimId = entry.getKey();
            pick -= entry.getValue().chunks;
            if (pick < 0) break;
        }
        if (dimId == null) return false;
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
        if (level == null) return false;
        long[] pages = survey.dims.get(dimId).pages.keySet().toLongArray();
        long page = pages[random.nextInt(pages.length)];
        double angle = random.nextDouble() * Math.PI * 2;
        int distance = 384 + random.nextInt(640);
        BlockPos start = new BlockPos(ChunkPos.getX(page) * 256 + 128 + (int) (Math.cos(angle) * distance), level.getSeaLevel(),
                ChunkPos.getZ(page) * 256 + 128 + (int) (Math.sin(angle) * distance));
        SurveyStore store = SurveyStore.get(server);
        if (store.stamp(survey, dimId, start.getX() >> 4, start.getZ() >> 4) != 0) return false;
        BlockPos place = level.findNearestMapStructure(PLACES, start, SEARCH_CHUNKS, false);
        if (place == null || !level.getWorldBorder().isWithinBounds(place) || store.stamp(survey, dimId, place.getX() >> 4, place.getZ() >> 4) != 0) return false;
        for (Pin pin : survey.pins) {
            if (pin.style() == Pin.CLUE && pin.dim().equals(dimId) && Math.hypot(pin.x() - place.getX(), pin.z() - place.getZ()) < BLUR * 2) return false;
        }
        survey.pins.add(new Pin(dimId, place.getX() + random.nextInt(BLUR * 2) - BLUR, place.getZ() + random.nextInt(BLUR * 2) - BLUR, Pin.CLUE, "", false));
        survey.changed();
        return true;
    }

    private static void announce(MinecraftServer server, Survey survey) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID id = AtlasLookup.getAtlasFromPlayerByConfig(player).get(BoundlessAtlas.SURVEY.get());
            if (Objects.equals(id, survey.id)) player.displayClientMessage(Component.translatable("message.boundless_atlas.rumour"), true);
        }
    }
}
