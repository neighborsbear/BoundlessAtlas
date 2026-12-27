package bear.boundlessatlas.client;

import bear.boundlessatlas.survey.Pin;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

final class Icons {
    private static final ResourceLocation PLAYER = decoration("player");
    private static final ResourceLocation CLUE = decoration("red_x");

    private Icons() {
    }

    private static ResourceLocation decoration(String name) {
        return ResourceLocation.withDefaultNamespace("textures/map/decorations/" + name + ".png");
    }

    static void player(GuiGraphics graphics, double x, double y, float yaw) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 10);
        // Sixteen directions, like the arrow on a vanilla map.
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(Math.round(yaw / 22.5f) * 22.5f + 180));
        graphics.blit(PLAYER, -4, -4, 0, 0, 8, 8, 8, 8);
        graphics.pose().popPose();
    }

    static void pin(GuiGraphics graphics, double x, double y, int style) {
        ResourceLocation texture = style == Pin.CLUE ? CLUE : decoration(DyeColor.byId(style).getName() + "_banner");
        graphics.pose().pushPose();
        graphics.pose().translate(Math.round(x), Math.round(y), 9);
        graphics.blit(texture, -4, style == Pin.CLUE ? -4 : -7, 0, 0, 8, 8, 8, 8);
        graphics.pose().popPose();
    }
}
