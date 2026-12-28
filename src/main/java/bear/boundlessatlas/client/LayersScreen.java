package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

/** What the map, the minimap and the world show, all in one place. */
final class LayersScreen extends Screen {
    private static final int COLUMNS = 3;
    private static final int CELL = 104;
    private static final int WIDTH = COLUMNS * CELL + 14;
    private static final List<Integer> DISTANCES = List.of(0, 64, 128, 256, 512, 1000, 2000, 10000);
    private static final List<Integer> SIZES = List.of(64, 80, 100, 120, 150, 200);

    @Nullable
    private final Screen parent;
    private int cell;
    private int minimapTop;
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
        return Math.max(4, (height - 252) / 2);
    }

    @Override
    protected void init() {
        cell = 0;
        pitch = Math.clamp((height - 52) / 10, 14, 20);
        int y = top() + 18;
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

        minimapTop = y + Math.ceilDiv(cell, COLUMNS) * pitch + 4;
        cell = 0;
        y = minimapTop + 12;
        toggle(y, "minimap", Config.MINIMAP);
        choice(y, "minimap_shape", Config.MINIMAP_SHAPE, Config.Shape.values());
        toggle(y, "minimap_rotate", Config.MINIMAP_ROTATE);
        number(y, "minimap_size", Config.MINIMAP_SIZE, SIZES);
        choice(y, "minimap_corner", Config.MINIMAP_CORNER, Config.Corner.values());
        toggle(y, "minimap_directions", Config.MINIMAP_DIRECTIONS);
        toggle(y, "minimap_coordinates", Config.MINIMAP_COORDINATES);
        toggle(y, "minimap_biome", Config.MINIMAP_BIOME);
        toggle(y, "minimap_time", Config.MINIMAP_TIME);

        int bottom = y + Math.ceilDiv(cell, COLUMNS) * pitch + 3;
        if (parent instanceof AtlasScreen map) {
            addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.export"), b -> {
                if (map.entry() != null) MapExport.start(map.survey(), map.entry());
                b.active = false;
            }).bounds(left() + 8, bottom, CELL * 2 - 2, pitch - 2).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left() + 8 + CELL * 2, bottom, CELL - 2, pitch - 2).build());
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
        graphics.drawString(font, Component.translatable("screen.boundless_atlas.minimap"), left() + 8, minimapTop, 0xFF4A2818, false);
    }
}
