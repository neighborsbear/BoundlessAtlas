package bear.boundlessatlas.survey;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * @param time    when it happened, in milliseconds; tells deaths apart
 * @param reached whether the player has been back since
 */
public record Death(ResourceLocation dim, BlockPos pos, long time, Component cause, boolean reached) {
    public static final Codec<Death> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("dim").forGetter(Death::dim),
            BlockPos.CODEC.fieldOf("pos").forGetter(Death::pos),
            Codec.LONG.fieldOf("time").forGetter(Death::time),
            ComponentSerialization.CODEC.fieldOf("cause").forGetter(Death::cause),
            Codec.BOOL.fieldOf("reached").forGetter(Death::reached)).apply(i, Death::new));

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dim);
        buf.writeBlockPos(pos);
        buf.writeLong(time);
        ComponentSerialization.STREAM_CODEC.encode(buf, cause);
        buf.writeBoolean(reached);
    }

    public static Death read(RegistryFriendlyByteBuf buf) {
        return new Death(buf.readResourceLocation(), buf.readBlockPos(), buf.readLong(), ComponentSerialization.STREAM_CODEC.decode(buf), buf.readBoolean());
    }
}
