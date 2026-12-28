package xaero.pac.common.parties.party.api;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
public interface IPartyMemberDynamicInfoSyncableAPI {
    UUID getPlayerId();
    double getX();
    double getZ();
    ResourceLocation getDimension();
}
