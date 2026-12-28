package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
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

    /** The picture around the origin, for looks that fill a square of sixteen. */
    private static void square(GuiGraphics graphics, int style) {
        // Those of vanilla are half as large, which keeps their pixels whole too.
        if (style >= FIRST_ART) graphics.blit(ART.get(style - FIRST_ART), -8, -8, 0, 0, 16, 16, 16, 16);
        else graphics.blit(PINS, -8, -8, (style - Pin.FIRST_ICON) * 16, 0, 16, 16, 256, 16);
    }

    static void player(GuiGraphics graphics, double x, double y, float yaw) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 13);
        // Sixteen directions, like the arrow on a vanilla map.
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(Math.round(yaw / 22.5f) * 22.5f + 180));
        graphics.blit(PLAYER, -4, -4, 0, 0, 8, 8, 8, 8);
        graphics.pose().popPose();
    }

    /** Whether the point lies on the marker's picture. */
    static boolean hits(double dx, double dy, int style) {
        return style < Pin.CLUE ? Math.abs(dx) <= 5 && dy >= -8 && dy <= 3 : Math.abs(dx) <= 8 && Math.abs(dy) <= 8;
    }

    /** For a list of markers: in the middle, whatever its foot is. */
    static void choice(GuiGraphics graphics, int x, int y, int style) {
        pin(graphics, x, style < Pin.CLUE ? y + 3 : y, style);
    }

    /** Everything centred on the point, above whatever else is there. */
    static void middle(GuiGraphics graphics, int x, int y, int style) {
        choice(graphics, x, y, style);
    }

    /** For the narrow bar of a compass: icons at the size of the banners. */
    static void small(GuiGraphics graphics, int x, int y, int style) {
        if (style < Pin.FIRST_ICON) {
            choice(graphics, x, y, style);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        double scale = MapPainter.guiScale();
        // The nearest size that keeps the icon's pixels whole.
        float size = (float) (Math.max(1, Math.ceil(scale * 0.75)) / scale);
        graphics.pose().scale(size, size, 1);
        square(graphics, style);
        graphics.pose().popPose();
    }

    static void pin(GuiGraphics graphics, double x, double y, int style) {
        if (style >= Pin.FIRST_ICON) {
            graphics.pose().pushPose();
            graphics.pose().translate(Math.round(x), Math.round(y), 9);
            square(graphics, style);
            graphics.pose().popPose();
            return;
        }
        ResourceLocation texture = style == Pin.CLUE ? CLUE : decoration(DyeColor.byId(style).getName() + "_banner");
        graphics.pose().pushPose();
        graphics.pose().translate(Math.round(x), Math.round(y), 9);
        graphics.blit(texture, -4, style == Pin.CLUE ? -4 : -7, 0, 0, 8, 8, 8, 8);
        graphics.pose().popPose();
    }
}
