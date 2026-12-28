package com.stereowalker.unionlib.insert.handler.living;
import com.stereowalker.unionlib.insert.InsertHandler;
public class LivingInsertHandler extends InsertHandler<LivingInsertHandler.Insert> {
    public record Insert(net.minecraft.world.entity.LivingEntity living) implements InsertHandler.Insert {}
}
