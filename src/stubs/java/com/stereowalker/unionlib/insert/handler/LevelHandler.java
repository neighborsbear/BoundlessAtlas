package com.stereowalker.unionlib.insert.handler;
import com.stereowalker.unionlib.insert.InsertHandler;
public class LevelHandler extends InsertHandler<LevelHandler.Insert> {
    public record Insert(net.minecraft.world.level.LevelAccessor level) implements InsertHandler.Insert {}
}
