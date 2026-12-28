package bear.boundlessatlas.client;

import bear.boundlessatlas.survey.ChunkRect;
import bear.boundlessatlas.survey.Layers;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import xaero.pac.client.api.OpenPACClientAPI;
import xaero.pac.client.claims.api.IClientClaimsManagerAPI;
import xaero.pac.common.claims.player.api.IPlayerChunkClaimAPI;

/** Claims and party members of Open Parties and Claims. */
final class ClaimsLink {
    record Claim(Object owner, int color) {
        boolean same(@Nullable Claim other) {
            return other != null && ((IPlayerChunkClaimAPI) owner).isSameClaimType((IPlayerChunkClaimAPI) other.owner);
        }
    }

    record Member(UUID id, ResourceLocation dim, double x, double z) {
    }

    private ClaimsLink() {
    }

    private static IClientClaimsManagerAPI claims() {
        return OpenPACClientAPI.get().getClaimsManager();
    }

    @Nullable
    static Claim at(ResourceLocation dim, int cx, int cz) {
        IPlayerChunkClaimAPI claim = claims().get(Layers.base(dim), cx, cz);
        return claim == null ? null : new Claim(claim, claims().getColor(claim, Layers.base(dim)) & 0xFFFFFF);
    }

    static Component name(Claim claim) {
        return claims().getFullName((IPlayerChunkClaimAPI) claim.owner);
    }

    static Component count() {
        return Component.translatable("screen.boundless_atlas.claims", claims().getClaimCount(), claims().getClaimLimit());
    }

    static void request(ResourceLocation dim, ChunkRect area, boolean claim) {
        IClientClaimsManagerAPI claims = claims();
        ResourceLocation base = Layers.base(dim);
        if (claim) claims.requestAreaClaim(base, area.minX(), area.minZ(), area.maxX(), area.maxZ(), claims.getClaimingMode());
        else claims.requestAreaUnclaim(base, area.minX(), area.minZ(), area.maxX(), area.maxZ(), claims.getClaimingMode());
    }

    static List<Member> party() {
        return OpenPACClientAPI.get().getClientPartyStorage().getPartyMemberDynamicInfoSyncableStorage().getAllStream()
                .filter(m -> m.getDimension() != null).map(m -> new Member(m.getPlayerId(), m.getDimension(), m.getX(), m.getZ())).toList();
    }
}
