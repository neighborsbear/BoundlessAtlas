package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.net.Net;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.utils.AtlasLookup;

/** What the client knows about maps besides their terrain. */
final class ClientMaps {
    private static final Map<UUID, Net.SurveyMeta> METAS = new HashMap<>();
    /** The map of the atlas in use, or null. */
    @Nullable
    static UUID active;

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
    }

    static void clear() {
        METAS.clear();
        active = null;
    }

    static void receive(CustomPacketPayload payload) {
        switch (payload) {
            case Net.SurveyMeta meta -> METAS.put(meta.survey(), meta);
            case Net.OpenMap open -> Minecraft.getInstance().setScreen(new AtlasScreen(open.survey(), open.view(), open.dim()));
            case Net.TileData tile -> TileCache.receive(tile);
            case Net.ChunksDrawn chunks -> TileCache.receive(chunks);
            case Net.Redrawn redrawn -> TileCache.redrawn(redrawn.survey());
            default -> {
            }
        }
    }
}
