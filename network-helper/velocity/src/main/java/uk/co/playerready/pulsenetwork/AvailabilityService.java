package uk.co.playerready.pulsenetwork;

import com.velocitypowered.api.proxy.*;
import com.velocitypowered.api.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.slf4j.Logger;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.LongSupplier;

/** Bounded asynchronous server-list pings; never transfers a player automatically. */
final class AvailabilityService implements AutoCloseable {
    private final ProxyServer proxy;
    private final Logger logger;
    private final AvailabilityConfig config;
    private final LongSupplier time;
    private final Map<String, AvailabilityTracker> trackers = new ConcurrentHashMap<>();
    private final Set<String> pending = ConcurrentHashMap.newKeySet();
    private ScheduledTask task;
    private volatile boolean closed;
    AvailabilityService(ProxyServer proxy, Logger logger, AvailabilityConfig config, LongSupplier time) {
        this.proxy = proxy; this.logger = logger; this.config = config; this.time = time;
        config.servers().forEach(s -> trackers.put(s, new AvailabilityTracker(config)));
    }
    void start(Object plugin) {
        task = proxy.getScheduler().buildTask(plugin, this::poll).repeat(Duration.ofSeconds(config.pollSeconds())).schedule();
        logger.info("Backend availability enabled: {} servers, outage {}s, recovery {}s, cooldown {}s.",
                trackers.size(), config.outageSeconds(), config.recoverySeconds(), config.cooldownSeconds());
    }
    void poll() {
        if (closed || !config.enabled()) return;
        for (String name : config.servers()) {
            if (!pending.add(name)) continue;
            var server = proxy.getServer(name);
            if (server.isEmpty()) { pending.remove(name); observe(name, false); continue; }
            try {
                server.get().ping().orTimeout(config.timeoutSeconds(), TimeUnit.SECONDS).whenComplete((ping, failure) -> {
                    try { observe(name, failure == null && ping != null); }
                    finally { pending.remove(name); }
                });
            } catch (RuntimeException failure) { pending.remove(name); observe(name, false); }
        }
    }
    private synchronized void observe(String server, boolean healthy) {
        if (!closed && trackers.get(server).sample(healthy, time.getAsLong())) announce(server);
    }
    private void announce(String server) {
        int delivered = 0;
        for (Player player : proxy.getAllPlayers()) {
            if (!config.canaries().isEmpty() && !config.canaries().contains(player.getUniqueId())) continue;
            if (player.getCurrentServer().map(c -> c.getServerInfo().getName().equals(server)).orElse(true)) continue;
            try { player.sendMessage(line(config, server, bedrock(player))); delivered++; }
            catch (RuntimeException failure) { logger.warn("Backend availability delivery failed for one recipient."); }
        }
        logger.info("Backend recovery {}: announcement delivered to {} other-server players.", server, delivered);
    }
    private boolean bedrock(Player player) {
        // Floodgate's API handles linked accounts too; deterministic UUID fallback when unavailable.
        if (proxy.getPluginManager().isLoaded("floodgate")) {
            try { return BedrockCheck.bedrock(player.getUniqueId()); }
            catch (RuntimeException | LinkageError ignored) { }
        }
        return player.getUniqueId().getMostSignificantBits() == 0;
    }
    static Component line(AvailabilityConfig config, String server, boolean bedrock) {
        Component base = Component.text(config.expand(config.message(), server), NamedTextColor.GREEN).append(Component.space());
        String command = "/server " + server;
        if (bedrock) return base.append(Component.text(config.expand(config.bedrock(), server), NamedTextColor.YELLOW))
                .append(Component.text(" (" + command + ")", NamedTextColor.GRAY));
        return base.append(Component.text(config.expand(config.button(), server), NamedTextColor.AQUA)
                .clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(HoverEvent.showText(Component.text(config.expand(config.hover(), server)))))
                .append(Component.text(" (or type " + command + ")", NamedTextColor.GRAY));
    }
    @Override public synchronized void close() { closed = true; if (task != null) task.cancel(); }
}
