package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.server.MapActions;
import bear.boundlessatlas.survey.ChunkRect;
import bear.boundlessatlas.survey.Geo;
import bear.boundlessatlas.survey.Layers;
import bear.boundlessatlas.survey.Pin;
import bear.boundlessatlas.world.MapSheetItem;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** The whole map: drag to move, scroll to zoom, right-click for markers, and scissors for sharing pieces of it. */
final class AtlasScreen extends Screen {
    private static final int EDGE = 12;
    private static final int BAR = 24;
    /** From here on names are always shown; further out only under the pointer. */
    private static final int NAMES_ZOOM = MapPainter.NATURAL - 1;
    private static final int MOBS_ZOOM = MapPainter.NATURAL - 1;
    private static int lastZoom = MapPainter.NATURAL + 1;

    private final UUID survey;
    private final Net.View view;
    private ResourceLocation dim;
    private double centerX;
    private double centerZ;
    private int zoom = lastZoom;
    private boolean placed;

    private boolean choosing;
    /** Corners of the chosen area in chunks. */
    @Nullable
    private int[] area;
    private boolean draggingArea;
    private boolean panning;
    /** The next click marks a place. */
    private boolean marking;
    /** A marker the button went down on, as long as the map was not dragged. */
    @Nullable
    private Place pressed;

    private Button dimensionButton;
    private Button chooseButton;
    private Button markButton;
    private Button listButton;
    private Button layersButton;
    private Button claimButton;
    private Button unclaimButton;
    private Button cutButton;
    private Button copyButton;
    private Button cancelButton;

    AtlasScreen(UUID survey, Net.View view, ResourceLocation dim) {
        super(Component.translatable("screen.boundless_atlas.map"));
        this.survey = survey;
        this.view = view;
        this.dim = dim;
    }

    @Override
    protected void init() {
        if (!placed) {
            placed = true;
            home();
        }
        int y = height - EDGE - 18;
        int x = EDGE;
        x = button(x, y, 20, Component.literal("-"), b -> zoomBy(-1, mapX() + mapWidth() / 2d, mapY() + mapHeight() / 2d));
        x = button(x, y, 20, Component.literal("+"), b -> zoomBy(1, mapX() + mapWidth() / 2d, mapY() + mapHeight() / 2d));
        x = button(x, y, 50, Component.translatable("button.boundless_atlas.home"), b -> home());
        x = button(x, y, 70, styleName(), b -> {
            nextStyle();
            b.setMessage(styleName());
        });
        dimensionButton = addRenderableWidget(Button.builder(MapSheetItem.dimensionName(dim), b -> nextDimension()).bounds(x, y, 80, 18).build());

        int right = width - EDGE;
        if (view == Net.View.ATLAS) {
            chooseButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.choose"), b -> choose(true)).bounds(right - 90, y, 90, 18).build());
            markButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.mark"), b -> marking = !marking)
                    .bounds(right - 54, y - 68, 50, 18).build());
            if (Compat.CLAIMS) {
                claimButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.claim"), b -> claim(true)).bounds(right - 84, y - 48, 80, 18).build());
                unclaimButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.unclaim"), b -> claim(false)).bounds(right - 84, y - 28, 80, 18).build());
            }
            cancelButton = addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> choose(false)).bounds(right - 50, y, 50, 18).build());
            copyButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.copy"), b -> cut(true)).bounds(right - 112, y, 60, 18).build());
            cutButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.cut"), b -> cut(false)).bounds(right - 174, y, 60, 18).build());
            listButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.places"), b -> minecraft.setScreen(new PlacesScreen(this))).bounds(right - 54, y - 48, 50, 18).build());
            layersButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.layers"), b -> minecraft.setScreen(new LayersScreen(this))).bounds(right - 54, y - 28, 50, 18).build());
        } else if (view == Net.View.SHEET) {
            Button paste = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.paste"), b -> {
                PacketDistributor.sendToServer(new Net.PasteSheet());
                onClose();
            }).bounds(right - 110, y, 110, 18).build());
            paste.active = ClientMaps.active != null;
        }
        updateButtons();
    }

    private int button(int x, int y, int width, Component text, Button.OnPress press) {
        addRenderableWidget(Button.builder(text, press).bounds(x, y, width, 18).build());
        return x + width + 2;
    }

    private void updateButtons() {
        Net.SurveyMeta meta = ClientMaps.meta(survey);
        dimensionButton.setMessage(MapSheetItem.dimensionName(dim));
        dimensionButton.active = meta != null && meta.dims().stream().anyMatch(d -> !d.dim().equals(dim));
        if (view != Net.View.ATLAS) return;
        chooseButton.visible = markButton.visible = listButton.visible = layersButton.visible = !choosing;
        cancelButton.visible = cutButton.visible = copyButton.visible = choosing;
        // The row has no room for both on a narrow window.
        dimensionButton.visible = !choosing;
        cutButton.active = copyButton.active = area != null && !tooLarge();
        if (Compat.CLAIMS) {
            claimButton.visible = unclaimButton.visible = choosing;
            claimButton.active = unclaimButton.active = area != null && !tooLarge();
        }
    }

    @Override
    public void tick() {
        updateButtons();
        if (view == Net.View.ATLAS && !survey.equals(ClientMaps.active)) onClose();
    }

    private int mapX() {
        return EDGE;
    }

    private int mapY() {
        return EDGE;
    }

    private int mapWidth() {
        return width - EDGE * 2;
    }

    private int mapHeight() {
        return height - EDGE * 2 - BAR;
    }

    /** GUI units per block. */
    private double scale() {
        return MapPainter.pixelsPerBlock(zoom) / MapPainter.guiScale();
    }

    private double blockX(double mouseX) {
        return centerX + (mouseX - mapX() - mapWidth() / 2d) / scale();
    }

    private double blockZ(double mouseY) {
        return centerZ + (mouseY - mapY() - mapHeight() / 2d) / scale();
    }

    private double screenX(double blockX) {
        return mapX() + mapWidth() / 2d + (blockX - centerX) * scale();
    }

    private double screenY(double blockZ) {
        return mapY() + mapHeight() / 2d + (blockZ - centerZ) * scale();
    }

    private boolean overMap(double x, double y) {
        return x >= mapX() && y >= mapY() && x < mapX() + mapWidth() && y < mapY() + mapHeight();
    }

    @Nullable
    Net.DimEntry entry() {
        Net.SurveyMeta meta = ClientMaps.meta(survey);
        if (meta == null) return null;
        return meta.dims().stream().filter(d -> d.dim().equals(dim)).findFirst().orElse(null);
    }

    /** To the player if they are on this map, else to the middle of what is drawn. */
    private void home() {
        LocalPlayer player = minecraft.player;
        Net.DimEntry entry = entry();
        if (view != Net.View.SHEET && player != null && player.level().dimension().location().equals(Layers.base(dim)) || entry == null) {
            centerX = player == null ? 0 : player.getX();
            centerZ = player == null ? 0 : player.getZ();
            return;
        }
        ChunkRect bounds = entry.bounds();
        centerX = (bounds.minX() + bounds.maxX() + 1) * 8d;
        centerZ = (bounds.minZ() + bounds.maxZ() + 1) * 8d;
        if (view == Net.View.SHEET) {
            double fit = Math.min(mapWidth() / (bounds.width() * 16d), mapHeight() / (bounds.height() * 16d)) * MapPainter.guiScale();
            zoom = MapPainter.ZOOM_COUNT - 1;
            while (zoom > 0 && MapPainter.pixelsPerBlock(zoom) > fit) zoom--;
        }
    }

    private void nextDimension() {
        Net.SurveyMeta meta = ClientMaps.meta(survey);
        if (meta == null || meta.dims().isEmpty()) return;
        List<ResourceLocation> dims = meta.dims().stream().map(Net.DimEntry::dim).toList();
        dim = dims.get((dims.indexOf(dim) + 1) % dims.size());
        area = null;
        home();
        updateButtons();
    }

    private static Component styleName() {
        return Component.translatable("style.boundless_atlas." + Config.STYLE.get().name().toLowerCase(java.util.Locale.ROOT));
    }

    private static void nextStyle() {
        Config.Style next = switch (Config.STYLE.get()) {
            case COLOR -> Config.Style.SEPIA;
            case SEPIA -> Config.Style.DRAWN;
            case DRAWN -> Config.Style.COLOR;
        };
        Config.STYLE.set(next);
        Config.STYLE.save();
        TileCache.clear();
    }

    private void zoomBy(int change, double mouseX, double mouseY) {
        double x = blockX(mouseX);
        double z = blockZ(mouseY);
        zoom = MapPainter.clampZoom(zoom + change);
        if (view != Net.View.SHEET) lastZoom = zoom;
        // The land under the pointer stays where it is.
        centerX += x - blockX(mouseX);
        centerZ += z - blockZ(mouseY);
    }

    private void choose(boolean on) {
        choosing = on;
        marking = false;
        area = null;
        draggingArea = false;
        updateButtons();
    }

    private ChunkRect chosen() {
        return ChunkRect.of(area[0], area[1], area[2], area[3]);
    }

    private boolean tooLarge() {
        ChunkRect rect = chosen();
        return rect.width() > MapActions.MAX_CUT || rect.height() > MapActions.MAX_CUT;
    }

    private void cut(boolean copy) {
        PacketDistributor.sendToServer(new Net.CutArea(dim, chosen(), copy));
        choose(false);
    }

    private void claim(boolean on) {
        ClaimsLink.request(dim, chosen(), on);
        choose(false);
    }

    UUID survey() {
        return survey;
    }

    /** Turns to the page with that place and puts it in the middle. */
    void show(Place place) {
        if (!Layers.base(dim).equals(place.dim())) dim = place.dim();
        placed = true;
        centerX = place.x() + 0.5;
        centerZ = place.z() + 0.5;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        if (!overMap(x, y)) return false;
        if (choosing && button == 0) {
            int cx = Mth.floor(blockX(x)) >> 4;
            int cz = Mth.floor(blockZ(y)) >> 4;
            area = new int[]{cx, cz, cx, cz};
            draggingArea = true;
            updateButtons();
        } else if (button == 1 && !choosing && view == Net.View.ATLAS) {
            Place near = placeAt(x, y);
            minecraft.setScreen(near == null ? place(x, y) : about(near));
        } else if (marking && button == 0) {
            marking = false;
            minecraft.setScreen(place(x, y));
        } else {
            pressed = button == 0 && !choosing && view == Net.View.ATLAS ? placeAt(x, y) : null;
            panning = true;
        }
        return true;
    }

    private Screen place(double x, double y) {
        return PinScreen.place(this, Layers.base(dim), Mth.floor(blockX(x)), Mth.floor(blockZ(y)));
    }

    @Nullable
    private Place placeAt(double x, double y) {
        // The one drawn last lies on top.
        for (Place place : places().reversed()) {
            if (place.dim().equals(Layers.base(dim)) && Icons.hits(x - screenX(place.x() + 0.5), y - screenY(place.z() + 0.5), place.style(), Config.MAP_ICON_SIZE.get())) return place;
        }
        return null;
    }

    private List<Place> places() {
        return Places.on(survey, view == Net.View.ATLAS);
    }

    private Screen about(Place place) {
        return place.pin() == null ? new PlacesScreen(this, place) : PinScreen.change(this, place.pin());
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (draggingArea) {
            area[2] = Mth.floor(blockX(x)) >> 4;
            area[3] = Mth.floor(blockZ(y)) >> 4;
            return true;
        }
        if (panning) {
            pressed = null;
            centerX -= dx / scale();
            centerZ -= dy / scale();
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        draggingArea = false;
        panning = false;
        updateButtons();
        if (pressed != null) {
            Place place = pressed;
            pressed = null;
            minecraft.setScreen(about(place));
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0 || !overMap(x, y)) return super.mouseScrolled(x, y, scrollX, scrollY);
        zoomBy(scrollY > 0 ? 1 : -1, x, y);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE && (choosing || marking)) {
            choose(false);
            return true;
        }
        if (super.keyPressed(key, scan, modifiers)) return true;
        InputConstants.Key pressed = InputConstants.getKey(key, scan);
        if (minecraft.options.keyInventory.isActiveAndMatches(pressed) || pressed.equals(ClientSetup.openMapKey())) {
            onClose();
            return true;
        }
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(graphics);
        MapPainter.frame(graphics, mapX(), mapY(), mapWidth(), mapHeight());
        MapPainter.paper(graphics, mapX(), mapY(), mapWidth(), mapHeight());
        MapPainter.paint(graphics, survey, dim, mapX(), mapY(), mapWidth(), mapHeight(), centerX, centerZ, zoom);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics, mouseX, mouseY, partial);
        graphics.enableScissor(mapX(), mapY(), mapX() + mapWidth(), mapY() + mapHeight());
        LocalPlayer player = minecraft.player;
        boolean here = player != null && player.level().dimension().location().equals(Layers.base(dim));
        boolean own = view == Net.View.ATLAS;
        double reachX = mapWidth() / 2d;
        double reachY = mapHeight() / 2d;
        if (own) {
            graphics.pose().pushPose();
            graphics.pose().translate(mapX() + reachX, mapY() + reachY, 0);
            graphics.drawManaged(() -> Overlays.draw(graphics, dim, centerX, centerZ, scale(), reachX, reachY, here));
            graphics.pose().popPose();
        }
        if (area != null) renderArea(graphics);
        else if (choosing && overMap(mouseX, mouseY)) renderChunk(graphics, Mth.floor(blockX(mouseX)) >> 4, Mth.floor(blockZ(mouseY)) >> 4);
        Radar.Projection projection = (x, z) -> {
            double sx = screenX(x);
            double sy = screenY(z);
            return sx < mapX() - 8 || sy < mapY() - 8 || sx > mapX() + mapWidth() + 8 || sy > mapY() + mapHeight() + 8 ? null : new double[]{sx, sy};
        };
        // Farther out they would all lie on top of each other.
        if (own && here && zoom >= MOBS_ZOOM) Radar.draw(graphics, player, partial, Config.MAP_MOB_SIZE.get(), projection);
        if (own && player != null) Radar.drawParty(graphics, player, dim, Config.MAP_MOB_SIZE.get(), projection);
        Place over = overMap(mouseX, mouseY) ? placeAt(mouseX, mouseY) : null;
        for (Place place : places()) {
            if (!place.dim().equals(Layers.base(dim))) continue;
            double x = screenX(place.x() + 0.5);
            double y = screenY(place.z() + 0.5);
            if (x < mapX() - 100 || y < mapY() - 20 || x > mapX() + mapWidth() + 100 || y > mapY() + mapHeight() + 20) continue;
            Icons.pin(graphics, x, y, place.style(), Config.MAP_ICON_SIZE.get());
            if (place.named() && (place.equals(over) || zoom >= NAMES_ZOOM && place.death() == null)) name(graphics, place, x, y, Config.MAP_ICON_SIZE.get());
        }
        if (here) Icons.player(graphics, screenX(player.getX()), screenY(player.getZ()), player.getYRot());
        graphics.disableScissor();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 20);
        renderText(graphics, mouseX, mouseY, ClientMaps.meta(survey));
        for (var widget : renderables) widget.render(graphics, mouseX, mouseY, partial);
        graphics.pose().popPose();
    }

    static void name(GuiGraphics graphics, Place place, double x, double y, int size) {
        var font = Minecraft.getInstance().font;
        graphics.pose().pushPose();
        graphics.pose().translate(Math.round(x), Math.round(y) + (int) Math.ceil(Icons.extent(place.style(), size) / 2) + 2, 9);
        int half = font.width(place.name()) / 2;
        graphics.fill(-half - 2, -1, half + 3, 9, 0xA0000000);
        graphics.drawString(font, place.name(), -half, 0, 0xFFFFFFFF);
        graphics.pose().popPose();
    }

    private void renderChunk(GuiGraphics graphics, int cx, int cz) {
        rectangle(graphics, new ChunkRect(cx, cz, cx, cz), 0x40FFFFFF, 0xFFFFFFFF);
    }

    private void renderArea(GuiGraphics graphics) {
        boolean bad = tooLarge();
        rectangle(graphics, chosen(), bad ? 0x50FF4040 : 0x40FFE080, bad ? 0xFFFF4040 : 0xFFFFE080);
    }

    private void rectangle(GuiGraphics graphics, ChunkRect rect, int fill, int line) {
        int x0 = (int) Math.round(screenX(rect.minX() * 16d));
        int y0 = (int) Math.round(screenY(rect.minZ() * 16d));
        int x1 = (int) Math.round(screenX((rect.maxX() + 1) * 16d));
        int y1 = (int) Math.round(screenY((rect.maxZ() + 1) * 16d));
        graphics.fill(x0, y0, x1, y1, fill);
        graphics.renderOutline(x0, y0, Math.max(1, x1 - x0), Math.max(1, y1 - y0), line);
    }

    private void renderText(GuiGraphics graphics, int mouseX, int mouseY, @Nullable Net.SurveyMeta meta) {
        List<Component> lines = new ArrayList<>();
        Net.DimEntry entry = entry();
        if (entry != null) lines.add(Component.translatable("screen.boundless_atlas.explored", entry.chunks()));
        if (meta != null && meta.people() > 1) lines.add(Component.translatable("screen.boundless_atlas.people", meta.people()));
        if (view == Net.View.ATLAS && minecraft.player != null) {
            lines.add(Component.translatable("screen.boundless_atlas.paper", minecraft.player.getInventory().countItem(Items.PAPER)));
        }
        if (view == Net.View.LECTERN) lines.add(Component.translatable("screen.boundless_atlas.lectern"));
        if (choosing) {
            if (area == null) lines.add(Component.translatable("screen.boundless_atlas.choose_hint"));
            else if (tooLarge()) lines.add(Component.translatable("message.boundless_atlas.too_large", MapActions.MAX_CUT));
            else lines.add(Component.translatable("screen.boundless_atlas.area", chosen().width(), chosen().height(), chosen().width() * 16, chosen().height() * 16));
        } else if (marking) {
            lines.add(Component.translatable("screen.boundless_atlas.mark_hint"));
        } else if (view == Net.View.ATLAS && overMap(mouseX, mouseY)) {
            lines.add(Component.translatable("screen.boundless_atlas.pin_hint"));
        }
        int y = mapY() + 4;
        for (Component line : lines) {
            label(graphics, line, mapX() + 4, y);
            y += 12;
        }
        if (overMap(mouseX, mouseY)) {
            int bx = Mth.floor(blockX(mouseX));
            int bz = Mth.floor(blockZ(mouseY));
            List<Component> about = new ArrayList<>();
            about.add(Component.literal("X " + bx + "  Z " + bz));
            // Asking for the biomes of a whole continent just for the pointer would be a waste.
            var kinds = zoom < NAMES_ZOOM - 3 ? null : TileCache.kinds(survey, dim, Geo.tileOfChunk(bx >> 4, 0), Geo.tileOfChunk(bz >> 4, 0));
            String kind = kinds == null ? null : kinds.kinds()[Geo.localIndex(bx >> 4, bz >> 4)];
            ResourceLocation biome = kind == null || kind.startsWith("#") ? null : ResourceLocation.tryParse(kind);
            if (biome != null) about.add(Component.translatable(biome.toLanguageKey("biome")));
            if (view == Net.View.ATLAS && Compat.CLAIMS && Config.CLAIMS.get()) {
                ClaimsLink.Claim claim = ClaimsLink.at(dim, bx >> 4, bz >> 4);
                if (claim != null) about.add(ClaimsLink.name(claim));
                if (choosing) about.add(ClaimsLink.count());
            }
            y = mapY() + 4;
            for (Component line : about) {
                label(graphics, line, mapX() + mapWidth() - font.width(line) - 6, y);
                y += 12;
            }
        }
    }

    private void label(GuiGraphics graphics, Component text, int x, int y) {
        graphics.fill(x - 2, y - 2, x + font.width(text) + 2, y + 10, 0xA0000000);
        graphics.drawString(font, text, x, y, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
