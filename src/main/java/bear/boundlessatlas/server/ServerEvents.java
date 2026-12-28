package bear.boundlessatlas.server;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import pepjebs.mapatlases.utils.AtlasLookup;

public final class ServerEvents {
    private ServerEvents() {
    }

    @SubscribeEvent
    static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Cartographer.tick(player);
        SurveySync.tick(player);
        Deaths.tick(player);
    }

    @SubscribeEvent
    static void serverTick(ServerTickEvent.Post event) {
        SurveyStore.get(event.getServer()).tick();
        Rumours.tick(event.getServer());
    }

    @SubscribeEvent
    static void levelSaved(LevelEvent.Save event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && SurveyStore.current() != null) SurveyStore.current().save();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Deaths.died(player);
    }

    @SubscribeEvent
    static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Deaths.send(player);
    }

    @SubscribeEvent
    static void mapUsed(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (!player.isSecondaryUseActive() || player.isSpectator() || !VanillaMaps.isFilledMap(event.getItemStack()) || AtlasLookup.getAtlasFromPlayerByConfig(player).isEmpty()) return;
        if (player instanceof ServerPlayer serverPlayer) VanillaMaps.paste(serverPlayer, event.getItemStack());
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void commands(RegisterCommandsEvent event) {
        MarkCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Cartographer.forget(player);
        SurveySync.forget(player);
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        SurveyStore.close();
        Cartographer.clear();
        SurveySync.clear();
        Rumours.clear();
    }
}
