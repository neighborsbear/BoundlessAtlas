package dev.gigaherz.hudcompass.waypoints;
import dev.gigaherz.hudcompass.icons.IIconData;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
public abstract class PointInfo<T extends PointInfo<T>> {
    public PointInfo(PointInfoType<T> type, boolean isDynamic, Component label, IIconData<?> icon) {}
    public void setLabel(Component text) {}
    public UUID getInternalId() { throw new AssertionError(); }
    public abstract Vec3 getPosition();
    public abstract Vec3 getPosition(Player player, float partialTicks);
    public boolean displayVerticalDistance(Player player) { throw new AssertionError(); }
    public void clientPoint() {}
    protected abstract void serializeAdditional(CompoundTag tag);
    protected abstract void deserializeAdditional(CompoundTag tag);
    protected abstract void serializeAdditional(FriendlyByteBuf buffer);
    protected abstract void deserializeAdditional(FriendlyByteBuf buffer);
}
