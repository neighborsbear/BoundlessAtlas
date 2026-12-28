package bear.boundlessatlas.server;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.survey.Death;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Where a player died. Belongs to the player, because the atlas may be lying at that very place. */
public final class Deaths {
    private static final int KEPT = 100;
    private static final int REACHED = 8;

    private Deaths() {
    }

    static void died(ServerPlayer player) {
        List<Death> deaths = new ArrayList<>(player.getData(BoundlessAtlas.DEATHS));
        deaths.add(new Death(player.level().dimension().location(), player.blockPosition(), System.currentTimeMillis(), player.getCombatTracker().getDeathMessage(), false));
        while (deaths.size() > KEPT) deaths.removeFirst();
        set(player, deaths);
    }

    static void tick(ServerPlayer player) {
        if (player.tickCount % 20 != 0 || !player.isAlive()) return;
        List<Death> deaths = player.getData(BoundlessAtlas.DEATHS);
        if (deaths.isEmpty()) return;
        Death last = deaths.getLast();
        if (last.reached() || !last.dim().equals(player.level().dimension().location()) || !last.pos().closerToCenterThan(player.position(), REACHED)) return;
        List<Death> changed = new ArrayList<>(deaths);
        changed.set(changed.size() - 1, new Death(last.dim(), last.pos(), last.time(), last.cause(), true));
        set(player, changed);
    }

    public static void forget(Net.ForgetDeath request, ServerPlayer player) {
        List<Death> deaths = new ArrayList<>(player.getData(BoundlessAtlas.DEATHS));
        if (deaths.removeIf(d -> d.time() == request.time())) set(player, deaths);
    }

    private static void set(ServerPlayer player, List<Death> deaths) {
        player.setData(BoundlessAtlas.DEATHS, List.copyOf(deaths));
        send(player);
    }

    static void send(ServerPlayer player) {
        SurveySync.send(player, new Net.DeathList(player.getData(BoundlessAtlas.DEATHS)));
    }
}
