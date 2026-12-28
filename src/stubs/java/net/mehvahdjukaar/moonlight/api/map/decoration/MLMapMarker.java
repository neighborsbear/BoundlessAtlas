package net.mehvahdjukaar.moonlight.api.map.decoration;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
public abstract class MLMapMarker<D extends MLMapDecoration> {
    public Holder<MLMapDecorationType<?, ?>> getType() { throw new AssertionError(); }
    public BlockPos getPos() { throw new AssertionError(); }
    public Optional<Component> getDisplayName() { throw new AssertionError(); }
}
