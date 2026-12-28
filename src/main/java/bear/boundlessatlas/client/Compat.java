package bear.boundlessatlas.client;

import net.neoforged.fml.ModList;

/** Mods that add to the map when they are there. The classes named ...Link may only be touched behind these. */
final class Compat {
    static final boolean HUD_COMPASS = ModList.get().isLoaded("hudcompass");
    static final boolean MOB_FACES = HUD_COMPASS && ModList.get().isLoaded("hudcompassfaces");
    static final boolean WAYSTONES = ModList.get().isLoaded("waystones");
    static final boolean CLAIMS = ModList.get().isLoaded("openpartiesandclaims");

    private Compat() {
    }
}
