package uk.co.playerready.pulsenetwork;

import com.velocitypowered.api.proxy.*;
import com.velocitypowered.api.proxy.server.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AvailabilityTest {
    AvailabilityConfig config() {
        var p = new Properties(); p.setProperty("enabled", "true"); p.setProperty("servers", "survival");
        p.setProperty("name.survival", "Survival"); return AvailabilityConfig.parse(p);
    }
    @Test void startupAndSteadyPingsNeverAnnounceEvenIfInitiallyOffline() {
        var t = new AvailabilityTracker(config());
        assertFalse(t.sample(false, 0)); assertFalse(t.sample(false, 60000));
        assertFalse(t.sample(true, 70000)); assertFalse(t.sample(true, 90000));
    }
    @Test void blipsDoNotAccumulateIntoAnOutage() {
        var t = new AvailabilityTracker(config()); t.sample(true, 0);
        for (long n = 1000; n < 100000; n += 10000) {
            assertFalse(t.sample(false, n)); assertFalse(t.sample(true, n + 5000));
        }
    }
    @Test void realOutageRequiresStableRecoveryAndResetsOnFailure() {
        var t = new AvailabilityTracker(config()); t.sample(true, 0);
        t.sample(false, 1000); t.sample(false, 16000);
        assertFalse(t.sample(true, 20000)); assertFalse(t.sample(true, 25000));
        assertFalse(t.sample(false, 29000)); assertFalse(t.sample(true, 35000));
        assertFalse(t.sample(true, 44000)); assertTrue(t.sample(true, 45000));
        assertFalse(t.sample(true, 60000));
    }
    @Test void cooldownConsumesRecoveryWithoutReplayingItLater() {
        var t = new AvailabilityTracker(config()); t.sample(true, 0);
        t.sample(false, 1000); t.sample(true, 20000); assertTrue(t.sample(true, 30000));
        t.sample(false, 40000); t.sample(true, 60000); assertFalse(t.sample(true, 70000));
        assertFalse(t.sample(true, 400000));
        t.sample(false, 410000); t.sample(true, 430000); assertTrue(t.sample(true, 440000));
    }
    @Test void templatesArePlainTextAndJavaHasExactCommandAndHover() {
        var props = new Properties(); props.setProperty("servers", "survival"); props.setProperty("name.survival", "<red>Survival");
        var c = AvailabilityConfig.parse(props); var java = AvailabilityService.line(c, "survival", false);
        assertTrue(PlainTextComponentSerializer.plainText().serialize(java).contains("<red>Survival"));
        var button = java.children().get(1);
        assertEquals("/server survival", button.clickEvent().value()); assertNotNull(button.hoverEvent());
        var bedrock = AvailabilityService.line(c, "survival", true);
        assertTrue(PlainTextComponentSerializer.plainText().serialize(bedrock).contains("Type /server survival"));
        assertTrue(bedrock.children().stream().allMatch(child -> child.clickEvent() == null && child.hoverEvent() == null));
    }
    @Test void configDefaultsOffAndRejectsCommandInjectionBadBoundsAndCanaries() {
        assertFalse(AvailabilityConfig.parse(new Properties()).enabled());
        for (String name : List.of("survival /stop", "lobby;stop", "../test")) {
            var p = new Properties(); p.setProperty("servers", name); assertThrows(IllegalArgumentException.class, () -> AvailabilityConfig.parse(p));
        }
        var p = new Properties(); p.setProperty("outage-seconds", "0"); assertThrows(IllegalArgumentException.class, () -> AvailabilityConfig.parse(p));
        p.clear(); p.setProperty("canary-players", "not-uuid"); assertThrows(IllegalArgumentException.class, () -> AvailabilityConfig.parse(p));
    }
    @Test void asynchronousPingRecoveryGoesOnlyToPlayersOnOtherServers() {
        var proxy = mock(ProxyServer.class, RETURNS_DEEP_STUBS); var server = mock(RegisteredServer.class);
        when(proxy.getServer("survival")).thenReturn(Optional.of(server));
        Player local = player("survival"), remote = player("lobby"), bedrock = player("minigamestest"), unconnected = mock(Player.class);
        when(bedrock.getUniqueId()).thenReturn(new UUID(0, 123));
        when(unconnected.getCurrentServer()).thenReturn(Optional.empty());
        when(proxy.getAllPlayers()).thenReturn(List.of(local, remote, bedrock, unconnected));
        when(server.ping()).thenReturn(CompletableFuture.completedFuture(mock(ServerPing.class)));
        var time = new AtomicLong(); var service = new AvailabilityService(proxy, mock(Logger.class), config(), time::get);
        service.poll();
        when(server.ping()).thenAnswer(i -> CompletableFuture.failedFuture(new RuntimeException("offline")));
        time.set(1000); service.poll(); time.set(16000); service.poll();
        when(server.ping()).thenReturn(CompletableFuture.completedFuture(mock(ServerPing.class)));
        time.set(20000); service.poll(); time.set(30000); service.poll(); service.poll();
        verify(local, never()).sendMessage(any(Component.class)); verify(unconnected, never()).sendMessage(any(Component.class));
        var line = org.mockito.ArgumentCaptor.forClass(Component.class);
        verify(remote).sendMessage(line.capture()); assertTrue(PlainTextComponentSerializer.plainText().serialize(line.getValue()).contains("[Click to join]"));
        verify(bedrock).sendMessage(line.capture()); assertTrue(PlainTextComponentSerializer.plainText().serialize(line.getValue()).contains("Type /server survival"));
        service.close();
    }
    @Test void pendingPingsAreBoundedAndLateCompletionAfterCloseDoesNothing() {
        var proxy = mock(ProxyServer.class); var server = mock(RegisteredServer.class);
        when(proxy.getServer("survival")).thenReturn(Optional.of(server));
        var future = new CompletableFuture<ServerPing>(); when(server.ping()).thenReturn(future);
        var service = new AvailabilityService(proxy, mock(Logger.class), config(), () -> 0);
        service.poll(); service.poll(); verify(server).ping(); service.close(); future.complete(mock(ServerPing.class));
        verify(proxy, never()).getAllPlayers(); service.poll(); verify(server).ping();
    }
    @Test void unknownRegistrationDoesNotAnnounceOnFirstAppearance() {
        var proxy = mock(ProxyServer.class); var time = new AtomicLong();
        when(proxy.getServer("survival")).thenReturn(Optional.empty());
        var service = new AvailabilityService(proxy, mock(Logger.class), config(), time::get);
        service.poll(); time.set(60000); service.poll();
        var server = mock(RegisteredServer.class); when(proxy.getServer("survival")).thenReturn(Optional.of(server));
        when(server.ping()).thenReturn(CompletableFuture.completedFuture(mock(ServerPing.class)));
        service.poll(); time.set(90000); service.poll(); verify(proxy, never()).getAllPlayers(); service.close();
    }
    @Test void disabledMonitorDoesNotPingAndCanaryFiltersOtherRecipients() {
        var proxy = mock(ProxyServer.class, RETURNS_DEEP_STUBS);
        var server = mock(RegisteredServer.class); when(proxy.getServer("survival")).thenReturn(Optional.of(server));
        var disabled = new AvailabilityService(proxy, mock(Logger.class), AvailabilityConfig.parse(new Properties()), () -> 0);
        disabled.poll(); verify(server, never()).ping(); disabled.close();
        Player selected = player("lobby"), excluded = player("lobby");
        var props = new Properties(); props.setProperty("enabled", "true"); props.setProperty("servers", "survival");
        props.setProperty("canary-players", selected.getUniqueId().toString());
        when(proxy.getAllPlayers()).thenReturn(List.of(selected, excluded));
        var time = new AtomicLong(); var service = new AvailabilityService(proxy, mock(Logger.class), AvailabilityConfig.parse(props), time::get);
        when(server.ping()).thenReturn(CompletableFuture.completedFuture(mock(ServerPing.class))); service.poll();
        when(server.ping()).thenAnswer(i -> CompletableFuture.failedFuture(new RuntimeException())); time.set(1000); service.poll();
        when(server.ping()).thenReturn(CompletableFuture.completedFuture(mock(ServerPing.class))); time.set(20000); service.poll();time.set(30000);service.poll();
        verify(selected).sendMessage(any(Component.class)); verify(excluded, never()).sendMessage(any(Component.class)); service.close();
    }
    private Player player(String backend) {
        var p = mock(Player.class); when(p.getUniqueId()).thenReturn(UUID.randomUUID());
        var connection = mock(ServerConnection.class); when(connection.getServerInfo()).thenReturn(new ServerInfo(backend, new InetSocketAddress("localhost", 25566)));
        when(p.getCurrentServer()).thenReturn(Optional.of(connection)); return p;
    }
}
