package bear.boundlessatlas.mixin.antiqueatlas;

import com.stereowalker.unionlib.api.collectors.InsertCollector;
import com.stereowalker.unionlib.insert.ClientInserts;
import hunternif.mc.impl.atlas.AntiqueAtlasClientSegment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AntiqueAtlasClientSegment.class, remap = false)
abstract class AntiqueAtlasClientSegmentMixin {
    @Shadow
    private static void lambda$registerInserts$0() {
        throw new AssertionError();
    }

    @Inject(method = "registerInserts", at = @At("HEAD"), cancellable = true)
    private void boundlessAtlas$registerInserts(InsertCollector collector, CallbackInfo ci) {
        collector.addInsert(ClientInserts.CLIENT_TICK_FINISH, insert -> lambda$registerInserts$0());
        ci.cancel();
    }
}
