package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.Config;
import bear.boundlessatlas.survey.Pin;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

final class Icons {
    private static final ResourceLocation PLAYER = decoration("player");
    private static final ResourceLocation CLUE = decoration("red_x");

    private static final ResourceLocation PINS = BoundlessAtlas.id("textures/gui/pins.png");

    /** Looks from here on belong to {@link #ART}. Only this client uses these numbers. */
    static final int FIRST_ART = 1000;
    private static final List<ResourceLocation> ART = new ArrayList<>();

    private Icons() {
    }

    private static ResourceLocation decoration(String name) {
        return ResourceLocation.withDefaultNamespace("textures/map/decorations/" + name + ".png");
    }

    /** A look for the picture that a vanilla map decoration has. */
    static int art(String name) {
        ResourceLocation id = ResourceLocation.tryParse(name);
        if (id == null) return Pin.CLUE;
        ResourceLocation texture = id.withPath(p -> "textures/map/decorations/" + p + ".png");
        int known = ART.indexOf(texture);
        if (known >= 0) return FIRST_ART + known;
        if (Minecraft.getInstance().getResourceManager().getResource(texture).isEmpty()) return Pin.CLUE;
        ART.add(texture);
        return FIRST_ART + ART.size() - 1;
    }

    /** By how much a picture is enlarged to come nearest to that size, in screen pixels for each of its own. */
    static int zoom(int size, int pixels) {
        return Math.max(1, (int) Math.round(size * MapPainter.guiScale() / pixels));
    }

    private static int pixels(int style) {
        return style >= Pin.FIRST_ICON && style < FIRST_ART ? 16 : 8;
    }

    /** What an icon really takes up, in GUI units. */
    static double extent(int style, int size) {
        return zoom(size, pixels(style)) * pixels(style) / MapPainter.guiScale();
    }

    static void player(GuiGraphics graphics, double x, double y, float yaw) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 13);
        // Sixteen directions, like the arrow on a vanilla map.
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(Math.round(yaw / 22.5f) * 22.5f + 180));
        float scale = (float) (zoom(Config.ARROW_SIZE.get(), 8) / MapPainter.guiScale());
        graphics.pose().scale(scale, scale, 1);
        graphics.blit(PLAYER, -4, -4, 0, 0, 8, 8, 8, 8);
        graphics.pose().popPose();
    }

    /** Whether the point lies on the marker's picture. Small ones can be hit a little beside. */
    static boolean hits(double dx, double dy, int style, int size) {
        double half = Math.max(4, extent(style, size) / 2);
        return Math.abs(dx) <= half && (style < Pin.CLUE ? dy >= -half * 2 && dy <= half : Math.abs(dy) <= half);
    }

    /** For a list of markers: at full size and in the middle, whatever its foot is. */
    static void choice(GuiGraphics graphics, int x, int y, int style) {
        middle(graphics, x, y, 9, style, style < Pin.CLUE ? 8 : 16);
    }

    static void middle(GuiGraphics graphics, double x, double y, int z, int style, int size) {
        draw(graphics, x, style < Pin.CLUE ? y + extent(style, size) * 3 / 8 : y, z, style, size);
    }

    /** With its foot, or else its middle, on the point. */
    static void pin(GuiGraphics graphics, double x, double y, int style, int size) {
        draw(graphics, x, y, 9, style, size);
    }

    private static void draw(GuiGraphics graphics, double x, double y, int z, int style, int size) {
        double gui = MapPainter.guiScale();
        float scale = (float) (zoom(size, pixels(style)) / gui);
        graphics.pose().pushPose();
        graphics.pose().translate(Math.round(x * gui) / gui, Math.round(y * gui) / gui, z);
        graphics.pose().scale(scale, scale, 1);
        if (style >= FIRST_ART) graphics.blit(ART.get(style - FIRST_ART), -4, -4, 0, 0, 8, 8, 8, 8);
        else if (style >= Pin.FIRST_ICON) graphics.blit(PINS, -8, -8, (style - Pin.FIRST_ICON) * 16, 0, 16, 16, 256, 16);
        else if (style == Pin.CLUE) graphics.blit(CLUE, -4, -4, 0, 0, 8, 8, 8, 8);
        else graphics.blit(decoration(DyeColor.byId(style).getName() + "_banner"), -4, -7, 0, 0, 8, 8, 8, 8);
        graphics.pose().popPose();
    }
}
