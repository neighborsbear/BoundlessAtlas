package bear.boundlessatlas.mixin.antiqueatlas;

import com.stereowalker.unionlib.api.collectors.InsertCollector;
import com.stereowalker.unionlib.insert.Inserts;
import hunternif.mc.impl.atlas.AntiqueAtlas;
import hunternif.mc.impl.atlas.structure.StructureHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Registers Antique Atlas's listeners the way UnionLib 12.1 and later want them. */
@Mixin(value = AntiqueAtlas.class, remap = false)
abstract class AntiqueAtlasMixin {
    @Shadow
    private static void lambda$registerInserts$2(LevelAccessor level) {
        throw new AssertionError();
    }

    @Shadow
    private static void lambda$registerInserts$3(Player player) {
        throw new AssertionError();
    }

    @Shadow
    private static void lambda$registerInserts$4(LivingEntity living) {
        throw new AssertionError();
    }

    @Inject(method = "registerInserts", at = @At("HEAD"), cancellable = true)
    private void boundlessAtlas$registerInserts(InsertCollector collector, CallbackInfo ci) {
        collector.addInsert(Inserts.LEVEL_LOAD, insert -> lambda$registerInserts$2(insert.level()));
        collector.addInsert(Inserts.LOGGED_IN, insert -> lambda$registerInserts$3(insert.player()));
        collector.addInsert(Inserts.STRUCTURE_ADDED, insert -> StructureHandler.resolve(insert.structureStart(), insert.level()));
        collector.addInsert(Inserts.STRUCTURE_PIECE_ADDED, insert -> StructureHandler.resolve(insert.structurePiece(), insert.level()));
        collector.addInsert(Inserts.LIVING_TICK, insert -> lambda$registerInserts$4(insert.living()));
        ci.cancel();
    }
}
