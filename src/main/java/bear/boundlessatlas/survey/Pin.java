package bear.boundlessatlas.survey;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * @param style 0 to 15 are flags in the dye colours; {@link #CLUE} is a rumour rather than a place someone marked; from
 *              {@link #FIRST_ICON} on it is one of the icons in pins.png
 * @param name   may be empty
 * @param beacon whether it is shown in the world and on the compass
 * @param art    with {@link #ART}, whose picture among the decorations of vanilla maps it bears, else empty
 */
public record Pin(ResourceLocation dim, int x, int z, int style, String name, boolean beacon, String art) {
    /** Copied from a vanilla map, with the picture it had there. */
    public static final int ART = 100;
    public static final int CLUE = 16;
    public static final int FIRST_ICON = 17;
    public static final int ICONS = 14;
    public static final int MAX_NAME = 32;

    public Pin(ResourceLocation dim, int x, int z, int style, String name, boolean beacon) {
        this(dim, x, z, style, name, beacon, "");
    }

    public static Pin art(ResourceLocation dim, int x, int z, ResourceLocation art, String name, boolean beacon) {
        return new Pin(dim, x, z, ART, name, beacon, art.toString());
    }

    /** Whether a player may put it on a map. */
    public boolean valid() {
        if (name.length() > MAX_NAME) return false;
        if (style == ART) return !art.isEmpty() && ResourceLocation.tryParse(art) != null;
        return art.isEmpty() && style >= 0 && style < FIRST_ICON + ICONS && style != CLUE;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("dim", dim.toString());
        tag.putInt("x", x);
        tag.putInt("z", z);
        tag.putInt("style", style);
        if (!name.isEmpty()) tag.putString("name", name);
        if (!beacon) tag.putBoolean("quiet", true);
        if (!art.isEmpty()) tag.putString("art", art);
        return tag;
    }

    public static Pin load(CompoundTag tag) {
        return new Pin(ResourceLocation.parse(tag.getString("dim")), tag.getInt("x"), tag.getInt("z"), tag.getInt("style"), tag.getString("name"), !tag.getBoolean("quiet"), tag.getString("art"));
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dim);
        buf.writeInt(x);
        buf.writeInt(z);
        buf.writeByte(style);
        buf.writeUtf(name, MAX_NAME);
        buf.writeBoolean(beacon);
        buf.writeUtf(art);
    }

    public static Pin read(RegistryFriendlyByteBuf buf) {
        return new Pin(buf.readResourceLocation(), buf.readInt(), buf.readInt(), buf.readByte(), buf.readUtf(MAX_NAME), buf.readBoolean(), buf.readUtf());
    }
}
