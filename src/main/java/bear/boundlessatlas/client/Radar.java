package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import bear.boundlessatlas.survey.Layers;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;

/** Creatures around the player, wherever a map shows them. */
final class Radar {
    private static final int HOSTILE = 0xFFFF4A3D;
    private static final int ANIMAL = 0xFF6BE04E;
    private static final int PLAYER = 0xFFFFFFFF;
    private static final int ITEM = 0xFFFFE04A;

    /** Finds the place on the screen for a place in the world. */
    interface Projection {
        /** Null if it lies outside. */
        double[] at(double x, double z);
    }

    private Radar() {
    }

    static void draw(GuiGraphics graphics, LocalPlayer player, float partial, int size, Projection projection) {
        for (Entity entity : player.clientLevel.entitiesForRendering()) {
            int color = color(entity, player);
            if (color == 0 || Math.abs(entity.getY() - player.getY()) > Config.MOB_REACH.get() && !(entity instanceof AbstractClientPlayer)) continue;
            double[] at = projection.at(Mth.lerp(partial, entity.xo, entity.getX()), Mth.lerp(partial, entity.zo, entity.getZ()));
            if (at == null) continue;
            int below = entity instanceof AbstractClientPlayer other ? face(graphics, other.getSkin().texture(), at, size)
                    : entity instanceof LivingEntity mob ? mob(graphics, mob, at, color, size) : dot(graphics, at, 1, color);
            int height = Mth.floor(entity.getY()) - player.getBlockY();
            if (Config.HEIGHTS.get() && Math.abs(height) > 2 && !(entity instanceof ItemEntity)) small(graphics, height + (height > 0 ? "↑" : "↓"), at[0], Math.round(at[1]) + below);
        }
    }

    /** Party members too far away to be seen. */
    static void drawParty(GuiGraphics graphics, LocalPlayer player, ResourceLocation dim, int size, Projection projection) {
        if (!Compat.CLAIMS || !Config.PARTY.get()) return;
        for (ClaimsLink.Member member : ClaimsLink.party()) {
            if (member.id().equals(player.getUUID()) || !member.dim().equals(Layers.base(dim)) || Config.PLAYERS.get() && player.level().getPlayerByUUID(member.id()) != null) continue;
            double[] at = projection.at(member.x(), member.z());
            ResourceLocation skin = at == null ? null : skin(member.id());
            if (skin != null) face(graphics, skin, at, size);
        }
    }

    private static ResourceLocation skin(UUID id) {
        var connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
        return info == null ? null : info.getSkin().texture();
    }

    /** 0 if it is not to be shown. */
    private static int color(Entity entity, LocalPlayer player) {
        if (entity == player || entity.isInvisibleTo(player)) return 0;
        if (entity instanceof AbstractClientPlayer other) return Config.PLAYERS.get() && !other.isCrouching() && !other.isSpectator() ? PLAYER : 0;
        if (entity instanceof ItemEntity) return Config.ITEMS.get() ? ITEM : 0;
        if (!(entity instanceof LivingEntity living) || entity instanceof ArmorStand || !living.isAlive()) return 0;
        if (entity instanceof Enemy) return Config.HOSTILES.get() ? HOSTILE : 0;
        return Config.ANIMALS.get() ? ANIMAL : 0;
    }

    /** Each of these returns how far below its middle the picture ends. */
    private static int mob(GuiGraphics graphics, LivingEntity mob, double[] at, int color, int size) {
        double scale = MapPainter.guiScale();
        MobHeads.Head head = Compat.MOB_FACES ? MobHeads.of(mob, (int) (size * scale)) : null;
        if (head == null) return dot(graphics, at, 2, color);
        graphics.pose().pushPose();
        graphics.pose().translate((Math.round(at[0] * scale) - head.width() / 2) / scale, (Math.round(at[1] * scale) - head.height() / 2) / scale, 8);
        graphics.pose().scale((float) (1 / scale), (float) (1 / scale), 1);
        graphics.blit(head.texture(), 0, 0, 0, 0, head.width(), head.height(), head.width(), head.height());
        graphics.pose().popPose();
        return Mth.ceil(head.height() / 2 / scale) + 1;
    }

    static int face(GuiGraphics graphics, ResourceLocation skin, double[] at, int size) {
        graphics.pose().pushPose();
        double gui = MapPainter.guiScale();
        int zoom = Icons.zoom(size, 8);
        graphics.pose().translate(Math.round(at[0] * gui) / gui, Math.round(at[1] * gui) / gui, 9);
        graphics.pose().scale((float) (zoom / gui), (float) (zoom / gui), 1);
        graphics.fill(-5, -5, 5, 5, 0xFF000000);
        PlayerFaceRenderer.draw(graphics, skin, -4, -4, 8, true, false);
        graphics.pose().popPose();
        return Mth.ceil(5 * zoom / gui) + 1;
    }

    private static int dot(GuiGraphics graphics, double[] at, int size, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(Math.round(at[0]), Math.round(at[1]), 7);
        graphics.fill(-size, -size, size + 1, size + 1, 0xFF000000);
        graphics.fill(1 - size, 1 - size, size, size, color);
        graphics.pose().popPose();
        return size + 2;
    }

    /** Writes at about half size, but still in whole pixels. */
    static void small(GuiGraphics graphics, String text, double x, double y) {
        var font = Minecraft.getInstance().font;
        double scale = MapPainter.guiScale();
        float size = (float) (Math.max(1, Math.round(scale / 2 + 0.01)) / scale);
        graphics.pose().pushPose();
        graphics.pose().translate((Math.round(x * scale) - Math.round(font.width(text) / 2f * size * scale)) / scale, Math.round(y * scale) / scale, 8);
        graphics.pose().scale(size, size, 1);
        graphics.drawString(font, text, 0, 0, 0xFFFFFFFF, true);
        graphics.pose().popPose();
    }
}
