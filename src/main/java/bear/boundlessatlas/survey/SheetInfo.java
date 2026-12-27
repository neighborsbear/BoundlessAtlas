package bear.boundlessatlas.survey;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** What a cut-out map item shows. The survey behind it never changes once drawn, so copies may share it. */
public record SheetInfo(UUID survey, ResourceLocation dim, ChunkRect rect, int chunks) {
    public static final Codec<SheetInfo> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("survey").forGetter(SheetInfo::survey),
            ResourceLocation.CODEC.fieldOf("dimension").forGetter(SheetInfo::dim),
            ChunkRect.CODEC.fieldOf("area").forGetter(SheetInfo::rect),
            Codec.INT.fieldOf("chunks").forGetter(SheetInfo::chunks)
    ).apply(i, SheetInfo::new));
    public static final StreamCodec<ByteBuf, SheetInfo> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SheetInfo::survey, ResourceLocation.STREAM_CODEC, SheetInfo::dim,
            ChunkRect.STREAM_CODEC, SheetInfo::rect, ByteBufCodecs.VAR_INT, SheetInfo::chunks, SheetInfo::new);
}
