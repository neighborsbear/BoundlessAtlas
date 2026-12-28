package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.Config;
import bear.boundlessatlas.survey.Pin;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

/** What the map, the minimap and the world show, all in one place. */
final class LayersScreen extends Screen {
    private static final int COLUMNS = 3;
    private static final int CELL = 104;
    private static final int WIDTH = COLUMNS * CELL + 14;
    private static final List<Integer> DISTANCES = List.of(0, 64, 128, 256, 512, 1000, 2000, 10000);
    private static final List<Integer> SIZES = List.of(64, 80, 100, 120, 150, 200);

    private static final int LARGEST = 32;

    private enum Tab {
        SHOWN, MINIMAP, SIZES
    }

    /** Draws an example beside a size setting. */
    private interface Example {
        void draw(GuiGraphics graphics, int x, int y);
    }

    private record Sample(int y, Example example) {
    }

    private static Tab tab = Tab.SHOWN;

    @Nullable
    private final Screen parent;
    private final List<Sample> samples = new ArrayList<>();
    private int cell;
    /** From one row to the next: closer together where the window is low. */
    private int pitch;

    LayersScreen(@Nullable Screen parent) {
        super(Component.translatable("screen.boundless_atlas.layers"));
        this.parent = parent;
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return Math.max(4, (height - 9 * pitch - 34) / 2);
    }

    @Override
    protected void init() {
        samples.clear();
        cell = 0;
        pitch = Math.clamp((height - 42) / 9, 14, 20);
        for (Tab one : Tab.values()) {
            Button button = addRenderableWidget(Button.builder(Component.translatable("tab.boundless_atlas." + one.name().toLowerCase(Locale.ROOT)), b -> {
                tab = one;
                rebuildWidgets();
            }).bounds(nextX(), nextY(top() + 18), CELL - 2, pitch - 2).build());
            button.active = tab != one;
        }
        cell = 0;
        int y = top() + 24 + pitch;
        switch (tab) {
            case SHOWN -> shown(y);
            case MINIMAP -> minimap(y);
            case SIZES -> sizes(y);
        }
        int bottom = top() + 27 + pitch * 8;
        if (parent instanceof AtlasScreen map) {
            addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.export"), b -> {
                if (map.entry() != null) MapExport.start(map.survey(), map.entry());
                b.active = false;
            }).bounds(left() + 8, bottom, CELL - 2, pitch - 2).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.all_settings"), b -> ModList.get().getModContainerById(BoundlessAtlas.ID)
                .ifPresent(mod -> minecraft.setScreen(new ConfigurationScreen(mod, this)))).bounds(left() + 8 + CELL, bottom, CELL - 2, pitch - 2).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left() + 8 + CELL * 2, bottom, CELL - 2, pitch - 2).build());
    }

    private void shown(int y) {
        toggle(y, "show_hostiles", Config.HOSTILES);
        toggle(y, "show_animals", Config.ANIMALS);
        toggle(y, "show_players", Config.PLAYERS);
        toggle(y, "show_items", Config.ITEMS);
        toggle(y, "show_heights", Config.HEIGHTS);
        number(y, "mob_reach", Config.MOB_REACH, List.of(8, 16, 32, 64, 128, 384));
        toggle(y, "show_deaths", Config.DEATHS);
        if (Compat.WAYSTONES) toggle(y, "show_waystones", Config.WAYSTONES);
        if (Compat.CLAIMS) {
            toggle(y, "show_claims", Config.CLAIMS);
            toggle(y, "show_party", Config.PARTY);
        }
        toggle(y, "show_trail", Config.TRAIL);
        toggle(y, "show_grid", Config.GRID);
        if (minecraft.getSingleplayerServer() != null) toggle(y, "show_slime_chunks", Config.SLIMES);
        toggle(y, "light_overlay", Config.LIGHT);
        toggle(y, "cave_view", Config.CAVE_VIEW);
        number(y, "beam_distance", Config.BEAM_DISTANCE, DISTANCES);
    }

    private void minimap(int y) {
        toggle(y, "minimap", Config.MINIMAP);
        choice(y, "minimap_shape", Config.MINIMAP_SHAPE, Config.Shape.values());
        toggle(y, "minimap_rotate", Config.MINIMAP_ROTATE);
        number(y, "minimap_size", Config.MINIMAP_SIZE, SIZES);
        choice(y, "minimap_corner", Config.MINIMAP_CORNER, Config.Corner.values());
        toggle(y, "minimap_directions", Config.MINIMAP_DIRECTIONS);
        toggle(y, "minimap_coordinates", Config.MINIMAP_COORDINATES);
        toggle(y, "minimap_biome", Config.MINIMAP_BIOME);
        toggle(y, "minimap_time", Config.MINIMAP_TIME);
    }

    private void sizes(int y) {
        iconSize(y, "map_icon_size", Config.MAP_ICON_SIZE);
        iconSize(y, "minimap_icon_size", Config.MINIMAP_ICON_SIZE);
        iconSize(y, "world_icon_size", Config.WORLD_ICON_SIZE);
        if (Compat.HUD_COMPASS) iconSize(y, "compass_icon_size", Config.COMPASS_ICON_SIZE);
        faceSize(y, "map_mob_size", Config.MAP_MOB_SIZE);
        faceSize(y, "minimap_mob_size", Config.MINIMAP_MOB_SIZE);
        size(y, "arrow_size", Config.ARROW_SIZE, 8, (graphics, sx, sy) -> Icons.player(graphics, sx, sy, 180));
    }

    private void iconSize(int y, String key, ModConfigSpec.IntValue value) {
        size(y, key, value, 16, (graphics, sx, sy) -> Icons.middle(graphics, sx, sy, 9, Pin.FIRST_ICON, value.get()));
    }

    private void faceSize(int y, String key, ModConfigSpec.IntValue value) {
        size(y, key, value, 8, (graphics, sx, sy) -> Radar.face(graphics, minecraft.player.getSkin().texture(), new double[]{sx, sy}, value.get()));
    }

    /** Offers just the sizes at which a picture of so many pixels stays sharp in this window. */
    private void size(int y, String key, ModConfigSpec.IntValue value, int pixels, Example example) {
        double gui = MapPainter.guiScale();
        List<Integer> zooms = IntStream.rangeClosed(1, Math.max(Icons.zoom(value.get(), pixels), (int) (LARGEST * gui / pixels))).boxed().toList();
        int at = y + samples.size() * pitch;
        addRenderableWidget(CycleButton.<Integer>builder(n -> Component.translatable("screen.boundless_atlas.times", n)).withValues(zooms).withInitialValue(Icons.zoom(value.get(), pixels))
                .create(left() + 8, at, CELL * 2 - 2, pitch - 2, name(key), (b, n) -> {
                    value.set((int) Math.ceil(n * pixels / gui));
                    value.save();
                }));
        samples.add(new Sample(at + pitch / 2 - 1, example));
    }

    private int nextX() {
        return left() + 8 + cell % COLUMNS * CELL;
    }

    private int nextY(int y) {
        return y + cell++ / COLUMNS * pitch;
    }

    private static Component name(String key) {
        return Component.translatable("boundless_atlas.configuration." + key);
    }

    private void toggle(int y, String key, ModConfigSpec.BooleanValue value) {
        int x = nextX();
        addRenderableWidget(CycleButton.onOffBuilder(value.get()).create(x, nextY(y), CELL - 2, pitch - 2, name(key), (b, on) -> {
            value.set(on);
            value.save();
        }));
    }

    private void number(int y, String key, ModConfigSpec.IntValue value, List<Integer> steps) {
        int x = nextX();
        int now = steps.stream().min(java.util.Comparator.comparingInt(s -> Math.abs(s - value.get()))).orElseThrow();
        addRenderableWidget(CycleButton.<Integer>builder(n -> n == 0 ? net.minecraft.network.chat.CommonComponents.OPTION_OFF : Component.literal(Integer.toString(n)))
                .withValues(steps).withInitialValue(now).create(x, nextY(y), CELL - 2, pitch - 2, name(key), (b, n) -> {
                    value.set(n);
                    value.save();
                }));
    }

    private <E extends Enum<E>> void choice(int y, String key, ModConfigSpec.EnumValue<E> value, E[] all) {
        int x = nextX();
        addRenderableWidget(CycleButton.<E>builder(e -> Component.translatable("value.boundless_atlas." + e.name().toLowerCase(Locale.ROOT)))
                .withValues(all).withInitialValue(value.get()).create(x, nextY(y), CELL - 2, pitch - 2, name(key), (b, e) -> {
                    value.set(e);
                    value.save();
                }));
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
        int bottom = children().stream().mapToInt(c -> c.getRectangle().bottom()).max().orElse(height) + 7;
        MapPainter.frame(graphics, left(), top(), WIDTH, bottom - top());
        graphics.fill(left(), top(), left() + WIDTH, bottom, 0xFFD9C39A);
        graphics.drawString(font, title, left() + 8, top() + 6, 0xFF4A2818, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        for (int i = 0; i < samples.size(); i++) {
            // Side by side in turns, so that large ones have room.
            samples.get(i).example.draw(graphics, left() + 8 + CELL * 2 + 24 + i % 2 * 48, samples.get(i).y);
        }
    }
}
