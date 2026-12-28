package bear.boundlessatlas.client;

import java.util.List;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.minecraft.world.entity.player.Player;

final class WaystonesLink {
    private WaystonesLink() {
    }

    static List<Place> known(Player player) {
        return WaystonesAPI.getActivatedWaystones(player).stream().filter(Waystone::isValid)
                .map(w -> new Place(w.getDimension().location(), w.getPos().getX(), w.getPos().getY(), w.getPos().getZ(), Place.WAYSTONE, w.getEffectiveName(), false, null, null))
                .toList();
    }
}
