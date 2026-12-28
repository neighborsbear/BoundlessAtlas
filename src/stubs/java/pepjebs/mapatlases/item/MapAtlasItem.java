package pepjebs.mapatlases.item;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import pepjebs.mapatlases.map_collection.EmptyMaps;
public class MapAtlasItem extends Item {
    public MapAtlasItem(Properties p) { super(p); }
    public static boolean isLocked(ItemStack stack) { throw new AssertionError(); }
    public static pepjebs.mapatlases.map_collection.MapCollection getMaps(ItemStack atlas, net.minecraft.world.level.Level level) { throw new AssertionError(); }
    public static EmptyMaps getEmptyMaps(ItemStack atlas) { throw new AssertionError(); }
    public static void syncAndOpenGui(ServerPlayer player, ItemStack atlas, Optional<BlockPos> lecternPos, boolean pinOnly) { throw new AssertionError(); }
}
