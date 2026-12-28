package hunternif.mc.impl.atlas.client;
import hunternif.mc.impl.atlas.client.texture.ITexture;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
public class TileTextureMap {
    public static TileTextureMap instance() { throw new AssertionError(); }
    public void autoRegister(ResourceLocation id, ResourceKey<Biome> biome) { throw new AssertionError(); }
    public boolean isRegistered(ResourceLocation tile) { throw new AssertionError(); }
    public ITexture getTexture(SubTile tile) { throw new AssertionError(); }
}
