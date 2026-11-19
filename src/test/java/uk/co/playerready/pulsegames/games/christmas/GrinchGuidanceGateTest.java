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
}
