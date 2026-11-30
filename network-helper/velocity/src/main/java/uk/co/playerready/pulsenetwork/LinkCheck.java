package uk.co.playerready.pulsenetwork;

import org.geysermc.floodgate.api.FloodgateApi;
import org.geysermc.floodgate.api.player.FloodgatePlayer;
import java.util.UUID;

/** Kept separate so Velocity can load the helper without Floodgate installed (see BedrockCheck). */
final class LinkCheck {
    private LinkCheck() {}
    enum State { UNLINKED_BEDROCK, UNLINKED_JAVA, LINKED }

    static State of(UUID id) {
        FloodgateApi api = FloodgateApi.getInstance();
        FloodgatePlayer fp = api.getPlayer(id);
        if (fp != null) return fp.getLinkedPlayer() == null ? State.UNLINKED_BEDROCK : State.LINKED;
        try { return api.getPlayerLink().isLinkedPlayer(id).get(2, java.util.concurrent.TimeUnit.SECONDS) ? State.LINKED : State.UNLINKED_JAVA; }
        catch (Exception e) { return State.LINKED; } // link database unavailable: say nothing rather than guess
    }
}
