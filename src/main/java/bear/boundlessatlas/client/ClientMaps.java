package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.survey.Layers;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.utils.AtlasLookup;

/** What the client knows about maps besides their terrain. */
final class ClientMaps {
    private static final Map<UUID, Net.SurveyMeta> METAS = new HashMap<>();
    /** The map of the atlas in use, or null. */
    @Nullable
    static UUID active;
    private static final int CAVE_TICKS = 30;
    private static boolean underground;
    private static int settled;

    private ClientMaps() {
    }

    @Nullable
    static Net.SurveyMeta meta(UUID survey) {
        return METAS.get(survey);
    }

    static void tick(Minecraft minecraft) {
        if (minecraft.player == null) return;
        ItemStack atlas = AtlasLookup.getAtlasFromPlayerByConfig(minecraft.player);
        active = atlas.get(BoundlessAtlas.SURVEY.get());
        // A roof or a tunnel passed through is no reason to turn the page.
        boolean below = Config.CAVE_VIEW.get() && Layers.underground(minecraft.player);
        settled = below == underground ? 0 : settled + 1;
        if (settled > CAVE_TICKS) {
            underground = below;
            settled = 0;
        }
    }

    /** The map that shows where the player is. */
    static ResourceLocation layer(LocalPlayer player) {
        ResourceLocation dim = player.level().dimension().location();
        return underground && active != null && has(active, Layers.cave(dim)) ? Layers.cave(dim) : dim;
    }

    private static boolean has(UUID survey, ResourceLocation dim) {
        Net.SurveyMeta meta = METAS.get(survey);
        return meta != null && meta.dims().stream().anyMatch(d -> d.dim().equals(dim));
    }

    static void clear() {
        METAS.clear();
        active = null;
        underground = false;
    }

    static void receive(CustomPacketPayload payload) {
        switch (payload) {
            case Net.SurveyMeta meta -> METAS.put(meta.survey(), meta);
            case Net.OpenMap open -> {
                boolean cave = underground && open.view() == Net.View.ATLAS && has(open.survey(), Layers.cave(open.dim()));
                Minecraft.getInstance().setScreen(new AtlasScreen(open.survey(), open.view(), cave ? Layers.cave(open.dim()) : open.dim()));
            }
            case Net.DeathList list -> Places.deaths = list.deaths();
            case Net.TileData tile -> TileCache.receive(tile);
            case Net.ChunksDrawn chunks -> TileCache.receive(chunks);
            case Net.Redrawn redrawn -> TileCache.redrawn(redrawn.survey());
            default -> {
            }
        }
    }
}
