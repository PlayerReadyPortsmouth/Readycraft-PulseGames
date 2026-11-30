package uk.co.playerready.pulsegames.games.christmas;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import uk.co.playerready.pulsegames.core.game.GameInstance;

import java.lang.reflect.Method;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GrinchGuidanceGateTest {
    @Test void sharedCluesFailClosedAndRequireEveryHumanToBeEligible() throws Exception {
        GameInstance game = mock(GameInstance.class, RETURNS_DEEP_STUBS);
        YamlConfiguration config = new YamlConfiguration(); when(game.plugin().getConfig()).thenReturn(config);
        Player first = mock(Player.class), second = mock(Player.class);
        when(first.getUniqueId()).thenReturn(UUID.randomUUID()); when(second.getUniqueId()).thenReturn(UUID.randomUUID());
        when(game.players()).thenReturn(List.of(first, second));
        GrinchHuntGame logic = new GrinchHuntGame(game);
        Method gate = GrinchHuntGame.class.getDeclaredMethod("improved"); gate.setAccessible(true);
        assertEquals(false, gate.invoke(logic));
        config.set("christmas-guidance.grinchhunt.enabled", true);
        config.set("christmas-guidance.grinchhunt.canary-players", List.of(first.getUniqueId().toString()));
        assertEquals(false, gate.invoke(logic));
        config.set("christmas-guidance.grinchhunt.canary-players", List.of(first.getUniqueId().toString(), second.getUniqueId().toString()));
        assertEquals(true, gate.invoke(logic));
        config.set("christmas-guidance.grinchhunt.enabled", false);
        assertEquals(false, gate.invoke(logic));
    }
    @Test void villagersNeverLeaveFootprintsEvenWhenMethodIsInvoked() throws Exception {
        GameInstance game = mock(GameInstance.class, RETURNS_DEEP_STUBS);
        Player villager = mock(Player.class); when(villager.getUniqueId()).thenReturn(UUID.randomUUID());
        GrinchHuntGame logic = new GrinchHuntGame(game); World world = mock(World.class);
        Method add = GrinchHuntGame.class.getDeclaredMethod("addPrint", Player.class, Location.class, boolean.class); add.setAccessible(true);
        add.invoke(logic, villager, new Location(world, 0, 65, 0), false);
        var prints = GrinchHuntGame.class.getDeclaredField("prints"); prints.setAccessible(true);
        assertTrue(((List<?>) prints.get(logic)).isEmpty());
        verifyNoInteractions(world);
    }
    @Test void arenaBalanceSettingsReachTheGameAndGuidance() throws Exception {
        GameInstance game = mock(GameInstance.class, RETURNS_DEEP_STUBS);
        var settings = new YamlConfiguration(); when(game.arena().settings()).thenReturn(settings);
        var logic = new GrinchHuntGame(game);
        assertEquals(300, logic.timeLimitSeconds());
        settings.set("time-limit", 240); settings.set("timeout-held-min", 3);
        settings.set("carry-limit", 2); settings.set("bank-target", 10);
        settings.set("catch-radius", 2.5); settings.set("catch-hold-seconds", 2.5);
        assertEquals(240, logic.timeLimitSeconds());
        for (var entry : Map.<String,Object>of("carryLimit", 2, "bankTarget", 10, "heldMinimum", 3, "catchRadius", 2.5, "holdTicks", 50, "holdSeconds", "2.5").entrySet()) {
            var method = GrinchHuntGame.class.getDeclaredMethod(entry.getKey()); method.setAccessible(true);
            assertEquals(entry.getValue(), method.invoke(logic));
        }
        Player player = mock(Player.class); when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        assertTrue(logic.sidebar(player).stream().anyMatch(line -> line.contains("2.5s")));
        settings.set("catch-radius", Double.NaN); settings.set("catch-hold-seconds", Double.POSITIVE_INFINITY);
        var radius = GrinchHuntGame.class.getDeclaredMethod("catchRadius"); radius.setAccessible(true); assertEquals(2.2, radius.invoke(logic));
        var ticks = GrinchHuntGame.class.getDeclaredMethod("holdTicks"); ticks.setAccessible(true); assertEquals(60, ticks.invoke(logic));
    }
    @Test void configuredHoldUsesTwoPointFiveBlockRangeAndResetsOnSightOrRangeLoss() throws Exception {
        GameInstance game = mock(GameInstance.class, RETURNS_DEEP_STUBS);
        var settings = new YamlConfiguration(); when(game.arena().settings()).thenReturn(settings);
        settings.set("catch-radius", 2.5); settings.set("catch-hold-seconds", 2.5);
        var logic = new GrinchHuntGame(game); World world = mock(World.class);
        Player villager = mock(Player.class), grinch = mock(Player.class);
        when(villager.getUniqueId()).thenReturn(UUID.randomUUID()); when(grinch.getUniqueId()).thenReturn(UUID.randomUUID());
        when(villager.isSneaking()).thenReturn(true); when(villager.hasLineOfSight(grinch)).thenReturn(true);
        when(villager.getLocation()).thenReturn(new Location(world, 0, 65, 0)); when(grinch.getLocation()).thenReturn(new Location(world, 2.4, 65, 0));
        when(game.isActive(grinch)).thenReturn(true); when(game.alivePlayers()).thenReturn(List.of(villager, grinch));
        var grinches = GrinchHuntGame.class.getDeclaredField("grinches"); grinches.setAccessible(true);
        ((Set<UUID>)grinches.get(logic)).add(grinch.getUniqueId());
        // Isolate hold admission/progress from capture presentation; immunity avoids the latter.
        var immune = GrinchHuntGame.class.getDeclaredField("immuneUntil"); immune.setAccessible(true);
        ((Map<UUID,Integer>)immune.get(logic)).put(grinch.getUniqueId(), 1);
        var step = GrinchHuntGame.class.getDeclaredMethod("stepVillager", Player.class); step.setAccessible(true);
        var holds = GrinchHuntGame.class.getDeclaredField("holds"); holds.setAccessible(true);
        for (int i = 0; i < 24; i++) step.invoke(logic, villager);
        assertFalse(((Map<?,?>)holds.get(logic)).isEmpty()); // 48 ticks is still short.
        step.invoke(logic, villager); assertTrue(((Map<?,?>)holds.get(logic)).isEmpty()); // 50 consumes the completed hold.
        step.invoke(logic, villager); when(villager.hasLineOfSight(grinch)).thenReturn(false);
        step.invoke(logic, villager); assertTrue(((Map<?,?>)holds.get(logic)).isEmpty());
        when(villager.hasLineOfSight(grinch)).thenReturn(true);step.invoke(logic, villager);
        when(grinch.getLocation()).thenReturn(new Location(world, 2.51, 65, 0));
        step.invoke(logic, villager);assertTrue(((Map<?,?>)holds.get(logic)).isEmpty());
    }
}
