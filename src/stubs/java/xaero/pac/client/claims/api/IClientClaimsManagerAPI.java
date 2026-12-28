package xaero.pac.client.claims.api;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import xaero.pac.common.claims.player.api.IPlayerChunkClaimAPI;
import xaero.pac.common.claims.player.mode.api.IClaimingModeAPI;
public interface IClientClaimsManagerAPI {
    IPlayerChunkClaimAPI get(ResourceLocation dimension, int x, int z);
    int getColor(IPlayerChunkClaimAPI claim, ResourceLocation dimension);
    Component getFullName(IPlayerChunkClaimAPI claim);
    boolean isLoading();
    int getClaimCount();
    int getClaimLimit();
    IClaimingModeAPI getClaimingMode();
    void requestAreaClaim(ResourceLocation dimension, int left, int top, int right, int bottom, IClaimingModeAPI mode);
    void requestAreaUnclaim(ResourceLocation dimension, int left, int top, int right, int bottom, IClaimingModeAPI mode);
}
