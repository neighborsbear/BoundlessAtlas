package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.world.MapTableBlock;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.client.MapAtlasesClient;

@Mod(value = BoundlessAtlas.ID, dist = Dist.CLIENT)
public final class ClientSetup {
    private static final ResourceLocation THEIR_MINIMAP = ResourceLocation.fromNamespaceAndPath("map_atlases", "atlas");

    public ClientSetup(IEventBus bus, ModContainer container) {
        Net.clientHandler = ClientMaps::receive;
        MapTableBlock.openScreen = pos -> Minecraft.getInstance().setScreen(new PuzzleScreen(pos));
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(BoundlessAtlas.WALL_MAP.get(), WallMapRenderer::new));
        bus.addListener((RegisterGuiLayersEvent event) -> event.registerBelow(VanillaGuiLayers.DEBUG_OVERLAY, BoundlessAtlas.id("minimap"), Minimap::render));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            if (Minecraft.getInstance().level == null) return;
            ClientMaps.tick(Minecraft.getInstance());
            TileCache.tick();
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            TileCache.clear();
            ClientMaps.clear();
        });
        // Map Atlases' own minimap would show its unused vanilla maps.
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre event) -> {
            if (event.getName().equals(THEIR_MINIMAP)) event.setCanceled(true);
        });
    }

    /** Called from Map Atlases' own minimap zoom keys. */
    public static void minimapZoom(int change) {
        Minimap.changeZoom(change);
    }

    @Nullable
    static InputConstants.Key openMapKey() {
        KeyMapping mapping = MapAtlasesClient.OPEN_ATLAS_KEYBIND;
        return mapping == null ? null : mapping.getKey();
    }
}
