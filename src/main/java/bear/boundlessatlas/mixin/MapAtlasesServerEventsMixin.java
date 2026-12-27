package bear.boundlessatlas.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pepjebs.mapatlases.lifecycle.MapAtlasesServerEvents;

/** Stops atlases from filling up with vanilla maps, whose number and fixed scale are what this mod replaces. */
@Mixin(MapAtlasesServerEvents.class)
abstract class MapAtlasesServerEventsMixin {
    @Inject(method = "onPlayerTick", at = @At("HEAD"), cancellable = true)
    private static void boundlessAtlas$skip(ServerPlayer player, CallbackInfo info) {
        info.cancel();
    }
}
