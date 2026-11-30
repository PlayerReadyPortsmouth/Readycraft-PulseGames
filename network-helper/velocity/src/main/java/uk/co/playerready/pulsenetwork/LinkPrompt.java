package uk.co.playerready.pulsenetwork;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Once-a-day "link your accounts" reminder state: last-shown time per player, or opted out. Persisted so a restart does not re-nag. */
final class LinkPrompt {
    static final long DAY_MS = 86_400_000L;
    private static final long OFF = Long.MAX_VALUE;
    private final Path file;
    private final Map<UUID, Long> state = new ConcurrentHashMap<>();

    LinkPrompt(Path file) {
        this.file = file;
        if (!Files.exists(file)) return;
        try (var reader = Files.newBufferedReader(file)) {
            Properties p = new Properties(); p.load(reader);
            p.forEach((k, v) -> { try { state.put(UUID.fromString((String) k), Long.parseLong((String) v)); } catch (RuntimeException ignored) { } });
        } catch (IOException ignored) { } // unreadable file: prompt as if new, never block a join
    }

    /** True at most once per day per player, never after /linkprompt off; marks the prompt as shown. */
    boolean due(UUID id, long now) {
        Long last = state.get(id);
        if (last != null && (last == OFF || now - last < DAY_MS)) return false;
        state.put(id, now); save();
        return true;
    }

    void off(UUID id, boolean off) { if (off) state.put(id, OFF); else state.put(id, System.currentTimeMillis()); save(); }

    private synchronized void save() {
        Properties p = new Properties(); state.forEach((k, v) -> p.setProperty(k.toString(), Long.toString(v)));
        try (var writer = Files.newBufferedWriter(file)) { p.store(writer, "PulseNetwork link prompt"); } catch (IOException ignored) { }
    }

    static String message(boolean bedrock) {
        return bedrock
            ? "Link your Java account so your progress follows you: on Java run /linkaccount <your Bedrock gamertag> to get a code, then here run /linkaccount <your Java username> <code>. Hide this: /linkprompt off"
            : "Also play on Bedrock? Run /linkaccount <your Bedrock gamertag> to get a code, then on Bedrock run /linkaccount <your Java username> <code>. Hide this: /linkprompt off";
    }
}
