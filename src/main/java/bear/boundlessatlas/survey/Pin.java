package bear.boundlessatlas.survey;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** @param style 0 to 15 are dye colours; {@link #CLUE} is a rumour rather than a place someone marked */
public record Pin(ResourceLocation dim, int x, int z, int style) {
    public static final int CLUE = 16;

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("dim", dim.toString());
        tag.putInt("x", x);
        tag.putInt("z", z);
        tag.putInt("style", style);
        return tag;
    }

    public static Pin load(CompoundTag tag) {
        return new Pin(ResourceLocation.parse(tag.getString("dim")), tag.getInt("x"), tag.getInt("z"), tag.getInt("style"));
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dim);
        buf.writeInt(x);
        buf.writeInt(z);
        buf.writeByte(style);
    }

    public static Pin read(RegistryFriendlyByteBuf buf) {
        return new Pin(buf.readResourceLocation(), buf.readInt(), buf.readInt(), buf.readByte());
    }
}
