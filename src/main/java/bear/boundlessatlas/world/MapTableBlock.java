package bear.boundlessatlas.world;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Where cut-out maps are fitted together. It holds nothing; the pieces stay in the player's inventory. */
public class MapTableBlock extends Block {
    /** Set by the client. */
    public static Consumer<BlockPos> openScreen = pos -> {
    };

    public MapTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) openScreen.accept(pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
