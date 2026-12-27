package pepjebs.mapatlases.map_collection;
import net.minecraft.world.item.ItemStack;
import pepjebs.mapatlases.utils.MapType;
public class EmptyMaps {
    public int getCount(MapType type) { throw new AssertionError(); }
    public void addAndAssign(ItemStack stack, MapType type, int amount) { throw new AssertionError(); }
}
