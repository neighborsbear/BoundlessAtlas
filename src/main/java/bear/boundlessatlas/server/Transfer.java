package bear.boundlessatlas.server;

import bear.boundlessatlas.survey.ChunkRect;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * A redraw waiting to happen: chunks of one map are drawn into another, the newer drawing winning.
 *
 * @param dim  limits the transfer to one dimension; null takes everything
 * @param rect limits the transfer to an area; null takes everything
 * @param move whether the chunks are cut out of the source
 * @param by   who did it, or null if nobody combined anything with it
 */
public record Transfer(UUID from, UUID to, @Nullable ResourceLocation dim, @Nullable ChunkRect rect, boolean move, @Nullable UUID by) {
    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("from", from);
        tag.putUUID("to", to);
        if (dim != null) tag.putString("dim", dim.toString());
        if (rect != null) tag.putIntArray("rect", new int[]{rect.minX(), rect.minZ(), rect.maxX(), rect.maxZ()});
        tag.putBoolean("move", move);
        if (by != null) tag.putUUID("by", by);
        return tag;
    }

    static Transfer load(CompoundTag tag) {
        int[] r = tag.getIntArray("rect");
        return new Transfer(tag.getUUID("from"), tag.getUUID("to"),
                tag.contains("dim") ? ResourceLocation.parse(tag.getString("dim")) : null,
                r.length == 4 ? new ChunkRect(r[0], r[1], r[2], r[3]) : null,
                tag.getBoolean("move"), tag.hasUUID("by") ? tag.getUUID("by") : null);
    }
}
