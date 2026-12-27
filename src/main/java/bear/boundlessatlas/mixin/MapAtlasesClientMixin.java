package bear.boundlessatlas.mixin;

import bear.boundlessatlas.client.ClientSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pepjebs.mapatlases.client.MapAtlasesClient;

/** Lets Map Atlases' minimap zoom keys work our minimap. */
@Mixin(MapAtlasesClient.class)
abstract class MapAtlasesClientMixin {
    @Inject(method = "decreaseHoodZoom", at = @At("HEAD"), cancellable = true)
    private static void boundlessAtlas$out(CallbackInfo info) {
        ClientSetup.minimapZoom(-1);
        info.cancel();
    }

    @Inject(method = "increaseHoodZoom", at = @At("HEAD"), cancellable = true)
    private static void boundlessAtlas$in(CallbackInfo info) {
        ClientSetup.minimapZoom(1);
        info.cancel();
    }
}
