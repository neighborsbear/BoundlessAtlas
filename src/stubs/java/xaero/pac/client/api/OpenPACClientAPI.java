package xaero.pac.client.api;
import xaero.pac.client.claims.api.IClientClaimsManagerAPI;
import xaero.pac.client.parties.party.api.IClientPartyStorageAPI;
public final class OpenPACClientAPI {
    public static OpenPACClientAPI get() { throw new AssertionError(); }
    public IClientClaimsManagerAPI getClaimsManager() { throw new AssertionError(); }
    public IClientPartyStorageAPI getClientPartyStorage() { throw new AssertionError(); }
}
