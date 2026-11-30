package uk.co.playerready.pulsenetwork;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class LinkPromptTest {
    @TempDir Path dir;
    @Test void onceADayThenAgainAndPersists() {
        UUID id = UUID.randomUUID(); Path f = dir.resolve("p.properties");
        LinkPrompt p = new LinkPrompt(f);
        assertTrue(p.due(id, 1_000)); assertFalse(p.due(id, 2_000));
        assertFalse(new LinkPrompt(f).due(id, 3_000)); // survives a restart
        assertTrue(p.due(id, 1_000 + LinkPrompt.DAY_MS));
    }
    @Test void dismissIsPermanentUntilReenabled() {
        UUID id = UUID.randomUUID(); LinkPrompt p = new LinkPrompt(dir.resolve("p.properties"));
        p.off(id, true);
        assertFalse(p.due(id, Long.MAX_VALUE - 1));
        p.off(id, false); assertTrue(p.due(id, System.currentTimeMillis() + LinkPrompt.DAY_MS + 1));
    }
    @Test void messagesShowFullLinkaccountSyntax() {
        assertTrue(LinkPrompt.message(false).contains("/linkaccount <your Bedrock gamertag>"));
        assertTrue(LinkPrompt.message(false).contains("/linkaccount <your Java username> <code>"));
        assertTrue(LinkPrompt.message(true).contains("/linkaccount <your Bedrock gamertag>"));
        assertTrue(LinkPrompt.message(true).contains("/linkaccount <your Java username> <code>"));
    }
}
