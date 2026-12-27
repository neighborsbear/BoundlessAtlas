package bear.boundlessatlas.mixin;

import bear.boundlessatlas.server.MapActions;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pepjebs.mapatlases.item.MapAtlasItem;

/** Every way of opening an atlas, by hand, key or lectern, ends here. */
@Mixin(MapAtlasItem.class)
abstract class MapAtlasItemMixin {
    @Inject(method = "syncAndOpenGui", at = @At("HEAD"), cancellable = true)
    private static void boundlessAtlas$open(ServerPlayer player, ItemStack atlas, Optional<BlockPos> lectern, boolean pinOnly, CallbackInfo info) {
        if (!atlas.isEmpty()) MapActions.open(player, atlas, lectern);
        info.cancel();
    }
}
