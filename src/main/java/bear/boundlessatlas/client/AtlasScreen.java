package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.server.MapActions;
import bear.boundlessatlas.survey.ChunkRect;
import bear.boundlessatlas.survey.Pin;
import bear.boundlessatlas.world.MapSheetItem;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** The whole map: drag to move, scroll to zoom, right-click for markers, and scissors for sharing pieces of it. */
final class AtlasScreen extends Screen {
    private static final int EDGE = 12;
    private static final int BAR = 24;
    private static int lastZoom = MapPainter.NATURAL + 1;
    private static int pinStyle = DyeColor.RED.getId();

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

    private Button dimensionButton;
    private Button chooseButton;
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
            cancelButton = addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> choose(false)).bounds(right - 50, y, 50, 18).build());
            copyButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.copy"), b -> cut(true)).bounds(right - 112, y, 60, 18).build());
            cutButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.cut"), b -> cut(false)).bounds(right - 174, y, 60, 18).build());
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
        chooseButton.visible = !choosing;
        cancelButton.visible = cutButton.visible = copyButton.visible = choosing;
        // The row has no room for both on a narrow window.
        dimensionButton.visible = !choosing;
        cutButton.active = copyButton.active = area != null && !tooLarge();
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
    private Net.DimEntry entry() {
        Net.SurveyMeta meta = ClientMaps.meta(survey);
        if (meta == null) return null;
        return meta.dims().stream().filter(d -> d.dim().equals(dim)).findFirst().orElse(null);
    }

    /** To the player if they are on this map, else to the middle of what is drawn. */
    private void home() {
        LocalPlayer player = minecraft.player;
        Net.DimEntry entry = entry();
        if (view != Net.View.SHEET && player != null && player.level().dimension().location().equals(dim) || entry == null) {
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
            case SEPIA -> MapPainter.canDrawByHand() ? Config.Style.DRAWN : Config.Style.COLOR;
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
            pin(x, y);
        } else {
            panning = true;
        }
        return true;
    }

    private void pin(double x, double y) {
        Pin near = pinAt(x, y);
        if (near != null) PacketDistributor.sendToServer(new Net.EditPin(near, true));
        else PacketDistributor.sendToServer(new Net.EditPin(new Pin(dim, Mth.floor(blockX(x)), Mth.floor(blockZ(y)), pinStyle), false));
    }

    @Nullable
    private Pin pinAt(double x, double y) {
        Net.SurveyMeta meta = ClientMaps.meta(survey);
        if (meta == null) return null;
        for (Pin pin : meta.pins()) {
            if (pin.dim().equals(dim) && Math.abs(screenX(pin.x() + 0.5) - x) <= 4 && Math.abs(screenY(pin.z() + 0.5) - 3 - y) <= 5) return pin;
        }
        return null;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (draggingArea) {
            area[2] = Mth.floor(blockX(x)) >> 4;
            area[3] = Mth.floor(blockZ(y)) >> 4;
            return true;
        }
        if (panning) {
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
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0 || !overMap(x, y)) return super.mouseScrolled(x, y, scrollX, scrollY);
        if (hasShiftDown() && view == Net.View.ATLAS && !choosing) pinStyle = Math.floorMod(pinStyle + (scrollY > 0 ? 1 : -1), 16);
        else zoomBy(scrollY > 0 ? 1 : -1, x, y);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE && choosing) {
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
        super.render(graphics, mouseX, mouseY, partial);
        graphics.enableScissor(mapX(), mapY(), mapX() + mapWidth(), mapY() + mapHeight());
        if (area != null) renderArea(graphics);
        else if (choosing && overMap(mouseX, mouseY)) renderChunk(graphics, Mth.floor(blockX(mouseX)) >> 4, Mth.floor(blockZ(mouseY)) >> 4);
        Net.SurveyMeta meta = ClientMaps.meta(survey);
        if (meta != null) {
            for (Pin pin : meta.pins()) if (pin.dim().equals(dim)) Icons.pin(graphics, screenX(pin.x() + 0.5), screenY(pin.z() + 0.5), pin.style());
        }
        LocalPlayer player = minecraft.player;
        if (player != null && player.level().dimension().location().equals(dim)) Icons.player(graphics, screenX(player.getX()), screenY(player.getZ()), player.getYRot());
        graphics.disableScissor();
        renderText(graphics, mouseX, mouseY, meta);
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
        } else if (view == Net.View.ATLAS && overMap(mouseX, mouseY)) {
            lines.add(Component.translatable("screen.boundless_atlas.pin_hint", Component.translatable("color.minecraft." + DyeColor.byId(pinStyle).getName())));
        }
        int y = mapY() + 4;
        for (Component line : lines) {
            label(graphics, line, mapX() + 4, y);
            y += 12;
        }
        if (overMap(mouseX, mouseY)) {
            Component at = Component.literal("X " + Mth.floor(blockX(mouseX)) + "  Z " + Mth.floor(blockZ(mouseY)));
            label(graphics, at, mapX() + mapWidth() - font.width(at) - 6, mapY() + 4);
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
