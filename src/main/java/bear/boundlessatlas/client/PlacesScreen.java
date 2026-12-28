package bear.boundlessatlas.client;

import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.survey.Death;
import bear.boundlessatlas.survey.Layers;
import bear.boundlessatlas.survey.Pin;
import bear.boundlessatlas.world.MapSheetItem;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Everything worth finding again as a list: marked places, deaths and waystones. */
final class PlacesScreen extends Screen {
    private static final int ROW = 22;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int INK = 0xFF4A2818;
    private static final int FAINT = 0xFF80563A;

    private enum Tab {
        PINS, DEATHS, WAYSTONES
    }

    private static Tab tab = Tab.PINS;

    @Nullable
    private final Screen parent;
    private String search = "";
    private double scroll;
    @Nullable
    private Place selected;
    private List<Place> shown = List.of();

    private final List<Button> actions = new ArrayList<>();
    private Button showButton;
    private Button travelButton;
    private Button editButton;
    private Button beaconButton;
    private Button shareButton;
    private Button removeButton;

    PlacesScreen(@Nullable Screen parent) {
        super(Component.translatable("screen.boundless_atlas.places"));
        this.parent = parent;
    }

    PlacesScreen(Screen parent, Place selected) {
        this(parent);
        this.selected = selected;
        tab = selected.death() != null ? Tab.DEATHS : selected.style() == Place.WAYSTONE ? Tab.WAYSTONES : Tab.PINS;
    }

    private int left() {
        return (width - panelWidth()) / 2;
    }

    private int panelWidth() {
        return Math.min(340, width - 24);
    }

    private int listTop() {
        return 58;
    }

    private int listBottom() {
        return height - 60;
    }

    @Override
    protected void init() {
        int x = left() + 8;
        int each = (panelWidth() - 16 - 4) / 3;
        for (Tab one : Tab.values()) {
            if (one == Tab.WAYSTONES && !Compat.WAYSTONES) continue;
            Button button = addRenderableWidget(Button.builder(Component.translatable("tab.boundless_atlas." + one.name().toLowerCase(Locale.ROOT)), b -> {
                tab = one;
                selected = null;
                scroll = 0;
                rebuildWidgets();
            }).bounds(x, 16, each, 18).build());
            button.active = tab != one;
            x += each + 2;
        }
        EditBox box = new EditBox(font, left() + 8, 37, panelWidth() - 16, 16, Component.translatable("screen.boundless_atlas.search"));
        box.setHint(Component.translatable("screen.boundless_atlas.search"));
        box.setValue(search);
        box.setResponder(value -> {
            search = value;
            scroll = 0;
        });
        addRenderableWidget(box);

        actions.clear();
        showButton = action("button.boundless_atlas.show", this::show);
        travelButton = action("button.boundless_atlas.travel", () -> {
            PacketDistributor.sendToServer(new Net.Travel(selected.dim(), selected.x(), Optional.ofNullable(selected.y()), selected.z()));
            minecraft.setScreen(null);
        });
        editButton = action("button.boundless_atlas.edit", () -> minecraft.setScreen(PinScreen.change(this, selected.pin())));
        beaconButton = action("button.boundless_atlas.light", this::switchLight);
        shareButton = action("button.boundless_atlas.share", () -> PacketDistributor.sendToServer(new Net.SharePin(selected.pin())));
        removeButton = action("button.boundless_atlas.remove_pin", () -> {
            if (selected.death() != null) PacketDistributor.sendToServer(new Net.ForgetDeath(selected.death().time()));
            else PacketDistributor.sendToServer(new Net.EditPin(selected.pin(), true));
            selected = null;
        });
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left() + panelWidth() - 68, height - 34, 60, 18).build());
        refresh();
    }

    private Button action(String key, Runnable run) {
        Button button = addRenderableWidget(Button.builder(Component.translatable(key), b -> {
            if (selected != null) run.run();
        }).bounds(0, 0, 60, 18).build());
        actions.add(button);
        return button;
    }

    private void switchLight() {
        Pin old = selected.pin();
        Pin pin = new Pin(old.dim(), old.x(), old.z(), old.style(), old.name(), !old.beacon(), old.art());
        PacketDistributor.sendToServer(new Net.EditPin(old, true));
        PacketDistributor.sendToServer(new Net.EditPin(pin, false));
        selected = Place.of(pin);
    }

    private void show() {
        AtlasScreen map = parent instanceof AtlasScreen atlas ? atlas : ClientMaps.active == null ? null : new AtlasScreen(ClientMaps.active, Net.View.ATLAS, selected.dim());
        if (map == null) return;
        map.show(selected);
        minecraft.setScreen(map);
    }

    private void refresh() {
        List<Place> places = new ArrayList<>(switch (tab) {
            case PINS -> Places.on(ClientMaps.active, false);
            case DEATHS -> Places.deathPlaces().reversed();
            case WAYSTONES -> Places.waystones();
        });
        String wanted = search.strip().toLowerCase(Locale.ROOT);
        if (!wanted.isEmpty()) places.removeIf(p -> !title(p).getString().toLowerCase(Locale.ROOT).contains(wanted));
        if (tab != Tab.DEATHS) places.sort(Comparator.comparingDouble(this::distance));
        shown = places;
        scroll = Mth.clamp(scroll, 0, Math.max(0, shown.size() * ROW - (listBottom() - listTop())));

        boolean pin = selected != null && selected.pin() != null;
        boolean clue = pin && selected.pin().style() == Pin.CLUE;
        showButton.visible = selected != null && ClientMaps.active != null;
        travelButton.visible = selected != null && minecraft.player != null && minecraft.player.hasPermissions(2);
        editButton.visible = beaconButton.visible = pin && !clue;
        shareButton.visible = pin && !clue;
        removeButton.visible = pin || selected != null && selected.death() != null;
        if (pin) beaconButton.setMessage(Component.translatable(selected.pin().beacon() ? "button.boundless_atlas.light_off" : "button.boundless_atlas.light"));
        int x = left() + 8;
        int y = height - 54;
        for (Button button : actions) {
            if (!button.visible) continue;
            if (x + 60 > left() + panelWidth() - 8) {
                x = left() + 8;
                y += 20;
            }
            button.setPosition(x, y);
            x += 62;
        }
    }

    @Override
    public void tick() {
        refresh();
    }

    /** Places in other worlds come last. */
    private double distance(Place place) {
        LocalPlayer player = minecraft.player;
        if (player == null || !here(place)) return Double.MAX_VALUE;
        return Math.hypot(place.x() + 0.5 - player.getX(), place.z() + 0.5 - player.getZ());
    }

    private boolean here(Place place) {
        return minecraft.player != null && minecraft.player.level().dimension().location().equals(Layers.base(place.dim()));
    }

    private static Component title(Place place) {
        if (place.death() != null) return place.death().cause();
        return place.named() ? place.name() : Component.translatable(place.style() == Place.WAYSTONE ? "screen.boundless_atlas.waystone" : "screen.boundless_atlas.pin");
    }

    private Component detail(Place place) {
        String at = "X " + place.x() + (place.y() == null ? "" : " Y " + place.y()) + " Z " + place.z();
        var line = Component.empty().append(MapSheetItem.dimensionName(place.dim())).append("  " + at);
        if (here(place)) line.append("  ").append(Component.translatable("screen.boundless_atlas.distance", (int) distance(place)));
        Death death = place.death();
        if (death != null) line.append("  " + TIME.format(Instant.ofEpochMilli(death.time()).atZone(ZoneId.systemDefault())));
        return line;
    }

    @Nullable
    private Place at(double x, double y) {
        if (x < left() + 6 || x >= left() + panelWidth() - 6 || y < listTop() || y >= listBottom()) return null;
        int i = (int) ((y - listTop() + scroll) / ROW);
        return i < shown.size() ? shown.get(i) : null;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        Place place = at(x, y);
        if (place == null) return false;
        selected = place;
        refresh();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scroll -= scrollY * ROW;
        refresh();
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(graphics);
        MapPainter.frame(graphics, left(), 10, panelWidth(), height - 20);
        graphics.fill(left(), 10, left() + panelWidth(), height - 10, 0xFFD9C39A);
        graphics.fill(left() + 6, listTop() - 2, left() + panelWidth() - 6, listBottom() + 2, 0xFFEBDDBB);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        if (shown.isEmpty()) {
            Component none = Component.translatable("screen.boundless_atlas.no_places");
            graphics.drawString(font, none, (width - font.width(none)) / 2, (listTop() + listBottom()) / 2 - 4, FAINT, false);
        }
        graphics.enableScissor(left() + 6, listTop(), left() + panelWidth() - 6, listBottom());
        Place over = at(mouseX, mouseY);
        for (int i = (int) (scroll / ROW); i < shown.size(); i++) {
            int y = listTop() + i * ROW - (int) scroll;
            if (y >= listBottom()) break;
            Place place = shown.get(i);
            if (place.equals(selected)) graphics.fill(left() + 6, y, left() + panelWidth() - 6, y + ROW, 0xFFC9A877);
            else if (place == over) graphics.fill(left() + 6, y, left() + panelWidth() - 6, y + ROW, 0x40FFFFFF);
            Icons.choice(graphics, left() + 18, y + ROW / 2, place.style());
            line(graphics, title(place), y + 2, INK);
            line(graphics, detail(place), y + 12, FAINT);
        }
        graphics.disableScissor();
    }

    private void line(GuiGraphics graphics, Component text, int y, int color) {
        int room = panelWidth() - 40;
        graphics.drawString(font, font.width(text) <= room ? text.getString() : font.plainSubstrByWidth(text.getString(), room - 8) + "...", left() + 30, y, color, false);
    }
}
