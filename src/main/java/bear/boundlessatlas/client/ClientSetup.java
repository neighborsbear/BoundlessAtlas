package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.server.VanillaMaps;
import bear.boundlessatlas.world.MapTableBlock;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import pepjebs.mapatlases.client.MapAtlasesClient;

@Mod(value = BoundlessAtlas.ID, dist = Dist.CLIENT)
public final class ClientSetup {
    private static final ResourceLocation THEIR_MINIMAP = ResourceLocation.fromNamespaceAndPath("map_atlases", "atlas");

    /** Marks the place the player stands on without opening the map. */
    private static final KeyMapping MARK_HERE = new KeyMapping("key.boundless_atlas.mark_here", GLFW.GLFW_KEY_N, "key.categories.boundless_atlas");

    private static final KeyMapping LIST = new KeyMapping("key.boundless_atlas.places", GLFW.GLFW_KEY_U, "key.categories.boundless_atlas");
    private static final KeyMapping LAYERS = new KeyMapping("key.boundless_atlas.layers", InputConstants.UNKNOWN.getValue(), "key.categories.boundless_atlas");
    private static final KeyMapping TOGGLE = new KeyMapping("key.boundless_atlas.minimap", InputConstants.UNKNOWN.getValue(), "key.categories.boundless_atlas");
    /** Held down. */
    static final KeyMapping ENLARGE = new KeyMapping("key.boundless_atlas.enlarge", GLFW.GLFW_KEY_Z, "key.categories.boundless_atlas");

    public ClientSetup(IEventBus bus, ModContainer container) {
        Net.clientHandler = ClientMaps::receive;
        MapTableBlock.openScreen = pos -> Minecraft.getInstance().setScreen(new PuzzleScreen(pos));
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(BoundlessAtlas.WALL_MAP.get(), WallMapRenderer::new));
        bus.addListener((RegisterGuiLayersEvent event) -> event.registerBelow(VanillaGuiLayers.DEBUG_OVERLAY, BoundlessAtlas.id("minimap"), Minimap::render));
        bus.addListener((RegisterGuiLayersEvent event) -> event.registerBelow(VanillaGuiLayers.CROSSHAIR, BoundlessAtlas.id("beams"), Beams::onScreen));
        bus.addListener((RegisterKeyMappingsEvent event) -> List.of(MARK_HERE, LIST, LAYERS, TOGGLE, ENLARGE).forEach(event::register));
        NeoForge.EVENT_BUS.addListener(Beams::inWorld);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null) return;
            ClientMaps.tick(minecraft);
            while (MARK_HERE.consumeClick()) {
                if (ClientMaps.active == null || minecraft.screen != null) continue;
                minecraft.setScreen(PinScreen.place(null, minecraft.level.dimension().location(), minecraft.player.getBlockX(), minecraft.player.getBlockZ()));
            }
            while (LIST.consumeClick()) if (minecraft.screen == null) minecraft.setScreen(new PlacesScreen(null));
            while (LAYERS.consumeClick()) if (minecraft.screen == null) minecraft.setScreen(new LayersScreen(null));
            while (TOGGLE.consumeClick()) {
                Config.MINIMAP.set(!Config.MINIMAP.get());
                Config.MINIMAP.save();
            }
            Places.tick(minecraft.player);
            if (Config.LIGHT.get()) Darkness.tick(minecraft.player);
            Trail.tick(minecraft.player);
            MapExport.tick();
            TileCache.tick();
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            TileCache.clear();
            ClientMaps.clear();
            Places.clear();
            Trail.POINTS.clear();
            MapExport.stop();
            if (Compat.MOB_FACES) MobHeads.clear();
        });
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> {
            if (ClientMaps.active != null && VanillaMaps.isFilledMap(event.getItemStack())) {
                event.getToolTip().add(Component.translatable("tooltip.boundless_atlas.paste").withStyle(ChatFormatting.DARK_GRAY));
            }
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
