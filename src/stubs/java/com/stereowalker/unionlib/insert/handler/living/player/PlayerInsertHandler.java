package com.stereowalker.unionlib.insert.handler.living.player;
import com.stereowalker.unionlib.insert.InsertHandler;
public class PlayerInsertHandler extends InsertHandler<PlayerInsertHandler.Insert> {
    public record Insert(net.minecraft.world.entity.player.Player player) implements InsertHandler.Insert {}
}
