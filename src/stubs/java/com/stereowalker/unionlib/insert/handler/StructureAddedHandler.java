package com.stereowalker.unionlib.insert.handler;
import com.stereowalker.unionlib.insert.InsertHandler;
public class StructureAddedHandler extends InsertHandler<StructureAddedHandler.Insert> {
    public record Insert(net.minecraft.world.level.levelgen.structure.StructureStart structureStart, net.minecraft.server.level.ServerLevel level) implements InsertHandler.Insert {}
}
