package bear.boundlessatlas.test;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.server.MapActions;
import bear.boundlessatlas.survey.ChunkRect;
import bear.boundlessatlas.survey.SheetInfo;
import bear.boundlessatlas.world.MapTableBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import pepjebs.mapatlases.MapAtlasesMod;

@EventBusSubscriber(modid = "boundless_atlas_test", value = Dist.CLIENT)
public final class ClientTour {
    private static final boolean ON = System.getProperty("boundless_atlas.tour") != null;
    private static final ResourceLocation DIM = ResourceLocation.withDefaultNamespace("overworld");
    private record Step(int pause, Runnable run) {
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static int next;
    private static int wait;
    private static boolean started;
    private static BlockPos base;

    private ClientTour() {
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            if (mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
                started = true;
                createWorld(mc);
            }
            return;
        }
        if (mc.player == null || mc.level == null) return;
        if (STEPS.isEmpty()) {
            if ("world".equals(System.getProperty("boundless_atlas.tour"))) WorldTour.plan(mc);
            else plan(mc);
            wait = 60;
        }
        if (wait-- > 0) return;
        if (next == STEPS.size()) {
            mc.stop();
            next++;
        } else if (next < STEPS.size()) {
            Step step = STEPS.get(next++);
            step.run.run();
            wait = step.pause;
        }
    }

    private static void createWorld(Minecraft mc) {
        mc.options.pauseOnLostFocus = false;
        mc.options.renderDistance().set(8);
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        LevelSettings settings = new LevelSettings("tour", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("tour" + System.currentTimeMillis(), settings, new WorldOptions(20261228L, true, false),
                r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(), mc.screen);
    }

    static void step(int wait, Runnable run) {
        STEPS.add(new Step(wait, run));
    }

    static void server(int wait, Consumer<ServerPlayer> run) {
        step(wait, () -> {
            Minecraft mc = Minecraft.getInstance();
            var server = mc.getSingleplayerServer();
            server.execute(() -> run.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
        });
    }

    static void shoot(String name) {
        step(5, () -> {
            Minecraft mc = Minecraft.getInstance();
            Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {
            });
        });
    }

    static Screen screen() {
        return Minecraft.getInstance().screen;
    }

    static void press(String key) {
        step(5, () -> screen().children().stream().filter(c -> c instanceof Button b && b.visible && b.active && b.getMessage().equals(Component.translatable(key)))
                .map(Button.class::cast).findFirst().orElseThrow(() -> new IllegalStateException("no button " + key)).onPress());
    }

    private static void scroll(int times) {
        step(30, () -> {
            for (int i = 0; i < Math.abs(times); i++) screen().mouseScrolled(screen().width / 2d, screen().height / 2d, 0, Integer.signum(times));
        });
    }

    private static void drag(double x0, double y0, double x1, double y1) {
        screen().mouseClicked(x0, y0, 0);
        screen().mouseDragged(x1, y1, 0, x1 - x0, y1 - y0);
    }

    static void command(ServerPlayer player, String command) {
        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), command);
    }

    private static void plan(Minecraft mc) {
        server(20, p -> {
            base = p.blockPosition();
            command(p, "time set noon");
            command(p, "gamerule doDaylightCycle false");
            p.getInventory().setItem(0, new ItemStack(MapAtlasesMod.MAP_ATLAS.get()));
            p.getInventory().setItem(1, new ItemStack(Items.PAPER, 64));
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        });
        step(5, () -> mc.setScreen(null));
        for (int i = 0; i < 12; i++) {
            int at = i;
            server(110, p -> p.teleportTo(base.getX() + (at % 4) * 200, 150, base.getZ() + (at / 4) * 200));
        }
        shoot("01_minimap");
        server(60, p -> MapActions.open(p, p.getInventory().getItem(0), Optional.empty()));
        shoot("02_atlas");
        scroll(-2);
        shoot("03_atlas_far");
        press("style.boundless_atlas.color");
        step(40, () -> {
        });
        shoot("04_sepia");
        press("style.boundless_atlas.sepia");
        step(40, () -> {
        });
        shoot("05_drawn");
        scroll(2);
        shoot("05_drawn_near");
        scroll(-2);
        step(5, () -> Config.STYLE.set(Config.Style.COLOR));
        press("button.boundless_atlas.mark");
        step(5, () -> screen().mouseClicked(screen().width * 0.4, screen().height * 0.4, 0));
        step(5, () -> screen().mouseClicked(screen().width / 2d - 98 + 8 + 2 * 18 + 9, screen().height / 2d - 76 + 20 + 9, 0));
        step(5, () -> "Harbour 항구".chars().forEach(c -> screen().charTyped((char) c, 0)));
        shoot("05_mark");
        press("button.boundless_atlas.save_pin");
        step(5, () -> screen().mouseClicked(screen().width * 0.6, screen().height * 0.55, 1));
        step(5, () -> screen().mouseClicked(screen().width / 2d - 98 + 8 + 3 * 18 + 9, screen().height / 2d - 76 + 20 + 9, 0));
        step(20, () -> screen().keyPressed(257, 0, 0));
        shoot("05_marked");
        step(5, () -> {
            screen().mouseClicked(screen().width * 0.6, screen().height * 0.55, 0);
            screen().mouseReleased(screen().width * 0.6, screen().height * 0.55, 0);
        });
        shoot("05_mark_change");
        press("button.boundless_atlas.remove_pin");
        step(20, () -> {
        });
        shoot("05_mark_removed");
        press("button.boundless_atlas.choose");
        step(5, () -> drag(screen().width * 0.35, screen().height * 0.3, screen().width * 0.6, screen().height * 0.6));
        shoot("06_choose");
        step(20, () -> {
            screen().mouseReleased(0, 0, 0);
            screen().tick();
        });
        press("button.boundless_atlas.copy");
        step(5, () -> screen().onClose());
        // Four neighbouring pieces, cut like a player would.
        for (int i = 0; i < 4; i++) {
            int at = i;
            server(30, p -> {
                int cx = (base.getX() >> 4) + (at % 2) * 14;
                int cz = (base.getZ() >> 4) + (at / 2) * 12;
                MapActions.cut(new Net.CutArea(DIM, new ChunkRect(cx, cz, cx + 13, cz + 11), true), p);
            });
        }
        server(40, p -> {
            BlockPos at = p.blockPosition();
            for (int x = -6; x <= 6; x++) {
                for (int y = -2; y < 7; y++) {
                    p.level().setBlockAndUpdate(at.offset(x, y, -5), Blocks.SMOOTH_QUARTZ.defaultBlockState());
                    p.level().setBlockAndUpdate(at.offset(x, -2, y - 4), Blocks.SPRUCE_PLANKS.defaultBlockState());
                }
            }
            p.level().setBlockAndUpdate(at.offset(2, -1, -2), BoundlessAtlas.MAP_TABLE.get().defaultBlockState());
            base = at;
            p.teleportTo(p.serverLevel(), at.getX() + 0.5, at.getY() - 1, at.getZ() + 1.5, 180, 0);
        });
        step(30, () -> MapTableBlock.openScreen.accept(base.offset(2, -1, -2)));
        shoot("07_puzzle");
        step(5, ClientTour::fitPieces);
        shoot("08_puzzle_fitted");
        press("button.boundless_atlas.join");
        step(60, () -> {
        });
        shoot("09_puzzle_joined");
        step(5, () -> screen().onClose());
        server(20, p -> {
            for (int i = 0; i < 36; i++) {
                ItemStack stack = p.getInventory().getItem(i);
                SheetInfo sheet = stack.get(BoundlessAtlas.SHEET.get());
                if (sheet == null || sheet.rect().width() < 20) continue;
                p.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
                BlockPos wall = base.offset(0, 2, -5);
                p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(wall), Direction.SOUTH, wall, false)));
                p.serverLevel().getEntities(BoundlessAtlas.WALL_MAP.get(), e -> true).forEach(e -> {
                    e.interact(p, InteractionHand.MAIN_HAND);
                    e.interact(p, InteractionHand.MAIN_HAND);
                });
                return;
            }
            BoundlessAtlas.LOGGER.error("TOUR no joined map");
        });
        step(60, () -> {
        });
        shoot("10_wall");
        server(5, p -> {
            for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).has(BoundlessAtlas.SHEET.get())) p.getInventory().selected = 0;
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BoundlessAtlas.MAP_SHEET.get()));
        });
        shoot("11_item");
    }

    /** Drags every piece onto its place beside the first, reading the screen's own numbers. */
    private static void fitPieces() {
        try {
            Screen screen = screen();
            var piecesField = screen.getClass().getDeclaredField("pieces");
            piecesField.setAccessible(true);
            List<?> pieces = List.copyOf((List<?>) piecesField.get(screen));
            BoundlessAtlas.LOGGER.info("TOUR {} pieces", pieces.size());
            Object first = null;
            for (Object piece : pieces) {
                SheetInfo sheet = (SheetInfo) get(piece, "sheet");
                if (sheet.rect().width() != 14 || sheet.rect().height() != 12) continue;
                if (first == null) {
                    first = piece;
                    continue;
                }
                double x = call(screen, "screenX", call(piece, "left") + call(piece, "width") / 2);
                double y = call(screen, "screenY", call(piece, "top") + call(piece, "height") / 2);
                double scale = call(screen, "scale");
                double dx = ((double) get(first, "offsetX") - (double) get(piece, "offsetX")) * scale;
                double dy = ((double) get(first, "offsetZ") - (double) get(piece, "offsetZ")) * scale;
                drag(x, y, x + dx + 4, y + dy - 5);
                screen.mouseReleased(x + dx, y + dy, 0);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object get(Object target, String name) throws ReflectiveOperationException {
        var field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static double call(Object target, String name, double... args) throws ReflectiveOperationException {
        var method = args.length == 0 ? target.getClass().getDeclaredMethod(name) : target.getClass().getDeclaredMethod(name, double.class);
        method.setAccessible(true);
        return (double) (args.length == 0 ? method.invoke(target) : method.invoke(target, args[0]));
    }
}
