package bear.boundlessatlas.client;

import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.survey.Pin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** Icon and name of one marked place, on top of the map it was opened from. */
final class PinScreen extends Screen {
    private static final int COLUMNS = 10;
    private static final int CELL = 18;
    private static final int WIDTH = COLUMNS * CELL + 16;
    private static final int HEIGHT = 152;
    private static int lastStyle = Pin.FIRST_ICON;

    @Nullable
    private final Screen parent;
    /** The marker being changed, or null for a new one. */
    @Nullable
    private final Pin old;
    private final ResourceLocation dim;
    private final int x;
    private final int z;
    private int style;
    private String name;
    private boolean beacon;

    private PinScreen(@Nullable Screen parent, @Nullable Pin old, ResourceLocation dim, int x, int z) {
        super(Component.translatable(old == null ? "screen.boundless_atlas.new_pin" : "screen.boundless_atlas.pin"));
        this.parent = parent;
        this.old = old;
        this.dim = dim;
        this.x = x;
        this.z = z;
        style = old == null ? lastStyle : old.style();
        name = old == null ? "" : old.name();
        beacon = old == null || old.beacon();
    }

    static PinScreen place(@Nullable Screen parent, ResourceLocation dim, int x, int z) {
        return new PinScreen(parent, null, dim, x, z);
    }

    static PinScreen change(Screen parent, Pin pin) {
        return new PinScreen(parent, pin, pin.dim(), pin.x(), pin.z());
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    private boolean clue() {
        return old != null && old.style() == Pin.CLUE;
    }

    /** Icons first, then the flags. */
    private static int styleOf(int cell) {
        return cell < Pin.ICONS ? Pin.FIRST_ICON + cell : cell - Pin.ICONS;
    }

    @Override
    protected void init() {
        int y = top() + HEIGHT - 26;
        if (!clue()) {
            EditBox box = new EditBox(font, left() + 8, top() + 80, WIDTH - 16, 18, Component.translatable("screen.boundless_atlas.pin_name"));
            box.setHint(Component.translatable("screen.boundless_atlas.pin_name"));
            box.setMaxLength(Pin.MAX_NAME);
            box.setValue(name);
            box.setResponder(value -> name = value);
            addRenderableWidget(box);
            setInitialFocus(box);
            addRenderableWidget(CycleButton.onOffBuilder(beacon).create(left() + 8, top() + 102, WIDTH - 16, 18, Component.translatable("button.boundless_atlas.beacon"), (b, on) -> beacon = on));
            addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.save_pin"), b -> save()).bounds(left() + 8, y, 58, 18).build());
        }
        if (old != null) {
            addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.remove_pin"), b -> {
                PacketDistributor.sendToServer(new Net.EditPin(old, true));
                onClose();
            }).bounds(left() + 69, y, 58, 18).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(left() + WIDTH - 66, y, 58, 18).build());
    }

    private void save() {
        Pin pin = new Pin(dim, x, z, style, name.strip(), beacon, style == Pin.ART ? old.art() : "");
        if (style != Pin.ART) lastStyle = style;
        if (!pin.equals(old)) {
            if (old != null) PacketDistributor.sendToServer(new Net.EditPin(old, true));
            PacketDistributor.sendToServer(new Net.EditPin(pin, false));
        }
        onClose();
    }

    private int cellAt(double mouseX, double mouseY) {
        int column = (int) Math.floor((mouseX - left() - 8) / CELL);
        int row = (int) Math.floor((mouseY - top() - 20) / CELL);
        int cell = row * COLUMNS + column;
        return clue() || column < 0 || column >= COLUMNS || row < 0 || cell >= Pin.ICONS + 16 ? -1 : cell;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int cell = cellAt(mouseX, mouseY);
        if (cell < 0) return super.mouseClicked(mouseX, mouseY, button);
        style = styleOf(cell);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!clue() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && !(getFocused() instanceof Button)) {
            save();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        if (parent != null) parent.resize(minecraft, width, height);
        super.resize(minecraft, width, height);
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
        if (parent != null) parent.render(graphics, -1, -1, partial);
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 50);
        graphics.fill(0, 0, width, height, 0x60000000);
        MapPainter.frame(graphics, left(), top(), WIDTH, HEIGHT);
        graphics.fill(left(), top(), left() + WIDTH, top() + HEIGHT, 0xFFD9C39A);
        graphics.pose().popPose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics, mouseX, mouseY, partial);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 60);
        graphics.drawString(font, title, left() + 8, top() + 7, 0xFF4A2818, false);
        if (old != null && old.style() == Pin.ART) Icons.choice(graphics, left() + WIDTH - 16, top() + 65, Icons.art(old.art()));
        Component at = Component.literal("X " + x + "  Z " + z);
        graphics.drawString(font, at, left() + WIDTH - 8 - font.width(at), top() + 7, 0xFF80563A, false);
        int over = cellAt(mouseX, mouseY);
        for (int cell = 0; !clue() && cell < Pin.ICONS + 16; cell++) {
            int cx = left() + 8 + cell % COLUMNS * CELL;
            int cy = top() + 20 + cell / COLUMNS * CELL;
            if (styleOf(cell) == style) {
                graphics.fill(cx, cy, cx + CELL, cy + CELL, 0xFFFFF4D0);
                graphics.renderOutline(cx, cy, CELL, CELL, 0xFF4A2818);
            } else if (cell == over) {
                graphics.fill(cx, cy, cx + CELL, cy + CELL, 0x60FFFFFF);
            }
            Icons.choice(graphics, cx + CELL / 2, cy + CELL / 2, styleOf(cell));
        }
        for (var widget : renderables) widget.render(graphics, mouseX, mouseY, partial);
        graphics.pose().popPose();
    }
}
