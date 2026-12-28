package net.blay09.mods.waystones.api;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
public interface Waystone {
    Component getEffectiveName();
    ResourceKey<Level> getDimension();
    BlockPos getPos();
    boolean isValid();
}
