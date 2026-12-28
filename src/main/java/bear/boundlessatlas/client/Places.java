package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.survey.Death;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;

/** Collects marked places, deaths and waystones for everything that shows them. */
final class Places {
    static List<Death> deaths = List.of();
    private static List<Place> waystones = List.of();
    /** Those that go with the atlas in use. */
    static List<Place> current = List.of();

    private Places() {
    }

    static void tick(LocalPlayer player) {
        if (player.tickCount % 20 == 1) waystones = Compat.WAYSTONES ? WaystonesLink.known(player) : List.of();
        current = on(ClientMaps.active, true);
        if (Compat.HUD_COMPASS) HudCompassLink.show(player, current);
    }

    static void clear() {
        deaths = List.of();
        waystones = List.of();
        current = List.of();
    }

    /** @param own whether what the player knows by themselves is added to the markers of that map */
    static List<Place> on(@Nullable UUID survey, boolean own) {
        List<Place> places = new ArrayList<>();
        if (own && Config.WAYSTONES.get()) places.addAll(waystones);
        if (own && Config.DEATHS.get()) places.addAll(deathPlaces());
        Net.SurveyMeta meta = survey == null ? null : ClientMaps.meta(survey);
        if (meta != null) meta.pins().forEach(pin -> places.add(Place.of(pin)));
        return places;
    }

    static List<Place> waystones() {
        return waystones;
    }

    /** Oldest first. */
    static List<Place> deathPlaces() {
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < deaths.size(); i++) places.add(Place.of(deaths.get(i), i == deaths.size() - 1));
        return places;
    }
}
