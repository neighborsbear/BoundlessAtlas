package bear.boundlessatlas.server;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class ServerEvents {
    private ServerEvents() {
    }

    @SubscribeEvent
    static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Cartographer.tick(player);
        SurveySync.tick(player);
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
