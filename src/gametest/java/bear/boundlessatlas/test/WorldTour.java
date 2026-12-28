package bear.boundlessatlas.test;

import static bear.boundlessatlas.test.ClientTour.command;
import static bear.boundlessatlas.test.ClientTour.press;
import static bear.boundlessatlas.test.ClientTour.screen;
import static bear.boundlessatlas.test.ClientTour.server;
import static bear.boundlessatlas.test.ClientTour.shoot;
import static bear.boundlessatlas.test.ClientTour.step;

import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.server.MapActions;
import bear.boundlessatlas.server.VanillaMaps;
import bear.boundlessatlas.survey.Pin;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import pepjebs.mapatlases.MapAtlasesMod;

/** Places and creatures: in the world, on the compass, on the minimap and on the map. */
final class WorldTour {
    private static BlockPos base;

    private WorldTour() {
    }

    private static void pin(int dx, int dz, int style, String name) {
        PacketDistributor.sendToServer(new Net.EditPin(new Pin(Minecraft.getInstance().level.dimension().location(), base.getX() + dx, base.getZ() + dz, style, name, true), false));
    }

    private static void explorerMap(ServerPlayer player, int dx, int dz, int scale, Holder<MapDecorationType> type) {
        BlockPos at = base.offset(dx, 0, dz);
        ItemStack map = MapItem.create(player.serverLevel(), at.getX(), at.getZ(), (byte) scale, true, true);
        MapItem.renderBiomePreviewMap(player.serverLevel(), map);
        MapItemSavedData.addTargetDecoration(map, at, "+", type);
        VanillaMaps.paste(player, map);
    }

    static void plan(Minecraft mc) {
        server(100, p -> {
            BlockPos at = p.blockPosition();
            command(p, "time set noon");
            command(p, "gamerule doDaylightCycle false");
            command(p, "gamerule doMobSpawning false");
            command(p, "gamerule keepInventory true");
            command(p, "difficulty normal");
            int y = p.serverLevel().getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()) + 12;
            base = at.atY(y);
            command(p, "fill ~-14 " + (y - 1) + " ~-14 ~14 " + (y - 1) + " ~14 minecraft:grass_block");
            p.getInventory().setItem(0, new ItemStack(MapAtlasesMod.MAP_ATLAS.get()));
            p.getInventory().setItem(1, new ItemStack(Items.PAPER, 64));
            p.getInventory().setItem(2, new ItemStack(Items.COMPASS));
            p.teleportTo(p.serverLevel(), at.getX() + 0.5, y, at.getZ() + 0.5, 180, 0);
            String[] mobs = {"creeper", "zombie", "cow", "pig", "spider", "villager", "enderman", "sheep", "bee", "skeleton"};
            for (int i = 0; i < mobs.length; i++) {
                double turn = i * Math.PI * 2 / mobs.length + 0.3;
                command(p, "summon " + mobs[i] + " " + (at.getX() + 0.5 + Math.cos(turn) * 11) + " " + (y + (i % 3 == 2 ? 14 : 0)) + " " + (at.getZ() + 0.5 + Math.sin(turn) * 11) + " {NoAI:1b,NoGravity:1b,PersistenceRequired:1b}");
            }
        });
        step(100, () -> {
            mc.setScreen(null);
            pin(-6, -40, Pin.FIRST_ICON, "집");
            pin(60, -150, Pin.FIRST_ICON + 2, "항구");
            pin(-700, -900, Pin.FIRST_ICON + 4, "먼 별");
            pin(3, -90, 14, "");
        });
        if (ModList.get().isLoaded("waystones")) {
            server(40, p -> {
                BlockPos at = base.offset(4, 0, -5);
                ItemStack stone = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("waystones:waystone")));
                ItemStack atlas = p.getMainHandItem();
                p.setItemInHand(InteractionHand.MAIN_HAND, stone);
                p.gameMode.useItemOn(p, p.level(), stone, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false));
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
                p.setItemInHand(InteractionHand.MAIN_HAND, atlas);
            });
            step(40, () -> mc.setScreen(null));
        }
        shoot("20_world");
        server(40, p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.teleportTo(base.getX() + 10.5, base.getY(), base.getZ() - 11.5);
            command(p, "kill @s");
        });
        step(60, () -> mc.player.respawn());
        server(120, p -> {
            p.setGameMode(GameType.CREATIVE);
            p.teleportTo(p.serverLevel(), base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 180, 0);
        });
        step(20, () -> mc.player.setYRot(218));
        shoot("21_died");
        step(20, () -> mc.player.setYRot(200));
        step(20, () -> {
            Config.MINIMAP_SHAPE.set(Config.Shape.CIRCLE);
            Config.MINIMAP_ROTATE.set(true);
            Config.MINIMAP_ZOOM.set(10);
        });
        shoot("22_round");
        step(20, () -> {
            Config.MINIMAP_SHAPE.set(Config.Shape.SQUARE);
            Config.MINIMAP_TIME.set(true);
            Config.GRID.set(true);
            Config.LIGHT.set(true);
        });
        shoot("23_turned");
        step(20, () -> {
            Config.MINIMAP_ROTATE.set(false);
            Config.MINIMAP_ZOOM.set(9);
            Config.LIGHT.set(false);
            KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_Z), true);
        });
        shoot("24_large");
        step(5, () -> KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_Z), false));
        server(60, p -> MapActions.open(p, p.getInventory().getItem(0), Optional.empty()));
        shoot("25_atlas");
        if (ModList.get().isLoaded("openpartiesandclaims")) {
            press("button.boundless_atlas.choose");
            step(5, () -> {
                screen().mouseClicked(screen().width * 0.4, screen().height * 0.4, 0);
                screen().mouseDragged(screen().width * 0.55, screen().height * 0.6, 0, 1, 1);
            });
            step(5, () -> screen().mouseReleased(0, 0, 0));
            shoot("26_claiming");
            press("button.boundless_atlas.claim");
            step(40, () -> {
            });
            shoot("26_claimed");
        }
        press("button.boundless_atlas.places");
        step(10, () -> screen().mouseClicked(screen().width / 2d, 70, 0));
        shoot("27_pins");
        press("button.boundless_atlas.share");
        press("tab.boundless_atlas.deaths");
        step(10, () -> screen().mouseClicked(screen().width / 2d, 70, 0));
        shoot("28_deaths");
        if (ModList.get().isLoaded("waystones")) {
            press("tab.boundless_atlas.waystones");
            step(10, () -> screen().mouseClicked(screen().width / 2d, 70, 0));
            shoot("29_waystones");
        }
        press("button.boundless_atlas.show");
        shoot("30_shown");
        press("button.boundless_atlas.layers");
        shoot("31_layers");
        press("tab.boundless_atlas.minimap");
        shoot("31_layers_minimap");
        press("tab.boundless_atlas.sizes");
        shoot("31_layers_sizes");
        press("button.boundless_atlas.all_settings");
        shoot("31_settings");
        step(5, () -> screen().onClose());
        press("button.boundless_atlas.export");
        step(5, () -> mc.setScreen(null));
        // Maps like those of a cartographer or a shipwreck.
        server(60, p -> {
            explorerMap(p, 60, 80, 1, MapDecorationTypes.SWAMP_HUT);
            explorerMap(p, -260, 130, 2, MapDecorationTypes.PLAINS_VILLAGE);
            explorerMap(p, 380, -330, 2, MapDecorationTypes.WOODLAND_MANSION);
            explorerMap(p, 250, 180, 1, MapDecorationTypes.RED_X);
            MapActions.open(p, p.getInventory().getItem(0), Optional.empty());
        });
        step(30, () -> {
            for (int i = 0; i < 2; i++) screen().mouseScrolled(screen().width / 2d, screen().height / 2d, 0, -1);
        });
        shoot("34_vanilla_maps");
        step(20, () -> Config.STYLE.set(Config.Style.DRAWN));
        shoot("35_vanilla_drawn");
        press("button.boundless_atlas.places");
        press("tab.boundless_atlas.pins");
        shoot("36_vanilla_list");
        step(5, () -> {
            Config.STYLE.set(Config.Style.COLOR);
            mc.setScreen(null);
        });
        server(200, p -> {
            BlockPos at = base.atY(10);
            command(p, "fill " + (at.getX() - 14) + " 10 " + (at.getZ() - 14) + " " + (at.getX() + 14) + " 15 " + (at.getZ() + 14) + " minecraft:air");
            command(p, "fill " + (at.getX() - 14) + " 9 " + (at.getZ() - 14) + " " + (at.getX() + 14) + " 9 " + (at.getZ() - 4) + " minecraft:moss_block");
            command(p, "setblock " + at.getX() + " 10 " + (at.getZ() - 6) + " minecraft:glowstone");
            p.teleportTo(p.serverLevel(), at.getX() + 0.5, 10, at.getZ() + 0.5, 180, 0);
        });
        shoot("32_cave");
        server(60, p -> MapActions.open(p, p.getInventory().getItem(0), Optional.empty()));
        shoot("33_cave_atlas");
    }
}
