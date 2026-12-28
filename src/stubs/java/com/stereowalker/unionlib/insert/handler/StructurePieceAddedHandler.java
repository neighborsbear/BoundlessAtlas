package com.stereowalker.unionlib.insert.handler;
import com.stereowalker.unionlib.insert.InsertHandler;
public class StructurePieceAddedHandler extends InsertHandler<StructurePieceAddedHandler.Insert> {
    public record Insert(net.minecraft.world.level.levelgen.structure.StructurePiece structurePiece, net.minecraft.server.level.ServerLevel level) implements InsertHandler.Insert {}
}
