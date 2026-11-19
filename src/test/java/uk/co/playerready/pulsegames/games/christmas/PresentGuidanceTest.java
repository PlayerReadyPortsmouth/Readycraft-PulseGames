package uk.co.playerready.pulsegames.games.christmas;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import uk.co.playerready.pulsegames.core.game.GameInstance;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static uk.co.playerready.pulsegames.games.christmas.PresentRules.*;

class PresentGuidanceTest {
    @Test void disabledByDefaultAndCanaryDoesNotExposeGuidanceToOtherPlayers() {
        GameInstance game = mock(GameInstance.class, RETURNS_DEEP_STUBS);
        YamlConfiguration config = new YamlConfiguration(); when(game.plugin().getConfig()).thenReturn(config);
        Player player = mock(Player.class); UUID id = UUID.randomUUID(); when(player.getUniqueId()).thenReturn(id);
        assertFalse(PresentGuidance.enabled(game, player));
        config.set("christmas-guidance.presentpanic.enabled", true);
        assertTrue(PresentGuidance.enabled(game, player));
        config.set("christmas-guidance.presentpanic.canary-players", List.of(UUID.randomUUID().toString()));
        assertFalse(PresentGuidance.enabled(game, player));
        config.set("christmas-guidance.presentpanic.canary-players", List.of(id.toString()));
        assertTrue(PresentGuidance.enabled(game, player));
        config.set("christmas-guidance.presentpanic.enabled", false);
        assertFalse(PresentGuidance.enabled(game, player), "Runtime disable must take effect without constructing a new game");
    }
    @Test void everyRecipeNamesBothColoursAndUsesDistinctSymbols() {
        Set<String> symbols = new HashSet<>();
        for (Colour toy : Colour.values()) {
            symbols.add(PresentGuidance.symbol(toy));
            for (int team = 0; team < 4; team++) {
                Colour bow = PresentGuidance.bow(team);
                String recipe = PresentGuidance.recipe(new Present(toy, null, false, team, false), bow);
                assertTrue(recipe.contains(toy.name() + " toy"));
                assertTrue(recipe.contains(toy.name() + " paper"));
                assertTrue(recipe.contains(bow.name() + " bow"));
                assertTrue(PresentGuidance.completion(new Present(toy, toy, true, team, false), bow).contains("✔ " + bow.name()));
            }
        }
        assertEquals(4, symbols.size());
        assertEquals(Colour.BLUE, PresentGuidance.bow(1));
        assertEquals(Colour.GOLD, PresentGuidance.bow(3));
    }
    @Test void orderFollowsTopUnfinishedToyThenBowAndCanRepairWrongPaperWithoutLosingCargo() {
        Present red = new Present(Colour.RED, Colour.BLUE, true, 0, false);
        Present blue = new Present(Colour.BLUE, null, false, 0, false);
        Deque<Present> stack = new ArrayDeque<>(List.of(red, blue));
        assertEquals(blue, PresentGuidance.order(stack));
        PresentGuidance.wrapOrder(stack, Colour.BLUE);
        assertEquals(red, PresentGuidance.order(stack));
        PresentGuidance.wrapOrder(stack, Colour.RED);
        assertEquals(2, stack.size());
        assertEquals(Colour.RED, stack.getFirst().paper());
        assertFalse(stack.getFirst().bow(), "Repaired paper must need a fresh bow");
        assertNull(PresentGuidance.nextPaper(stack));
        assertEquals(Colour.BLUE, PresentGuidance.order(stack).toy());
        bowAll(stack);
        assertEquals(12, stack.stream().mapToInt(p -> score(p, false)).sum());
    }
    @Test void rivalPickupNeedsReceivingTeamsBowWhileOwnTeamAndLegacyKeepCompletedBow() {
        Present red = new Present(Colour.RED, Colour.RED, true, 0, false);
        Present bluePickup = PresentGuidance.pickedUp(red, 1, true);
        assertEquals(Colour.RED, bluePickup.paper()); assertFalse(bluePickup.bow());
        assertTrue(bluePickup.stolen()); assertEquals(1, bluePickup.lastTeam());
        assertEquals(3 + 1, score(bluePickup, false));
        assertTrue(PresentGuidance.completion(bluePickup, PresentGuidance.bow(1)).contains("✘ BLUE bow"));
        assertTrue(PresentGuidance.pickedUp(red, 0, true).bow());
        assertTrue(PresentGuidance.pickedUp(red, 1, false).bow());
    }
    @Test void navigationAccountsForPlayerFacingAndArrival() {
        Location south = new Location(null, 0, 65, 0, 0, 0);
        assertEquals("↑", PresentGuidance.direction(south, new Location(null, 0, 65, 10)));
        assertEquals("→", PresentGuidance.direction(south, new Location(null, -10, 65, 0)));
        assertEquals("←", PresentGuidance.direction(south, new Location(null, 10, 65, 0)));
        assertEquals("↓", PresentGuidance.direction(south, new Location(null, 0, 65, -10)));
        assertEquals("HERE", PresentGuidance.direction(south, new Location(null, 1, 65, 0)));
        south.setYaw(90);
        assertEquals("↑", PresentGuidance.direction(south, new Location(null, -10, 65, 0)));
    }
    @Test void wrongPaperIsGentleAndNamesTheRequiredColourWithoutStartingAClock() throws Exception {
        GameInstance game = mock(GameInstance.class, RETURNS_DEEP_STUBS);
        World world = mock(World.class); when(game.world()).thenReturn(world);
        YamlConfiguration settings = new YamlConfiguration(); when(game.arena().settings()).thenReturn(settings);
        settings.set("markers", List.of(Map.of("key", "pp.wrap.blue.1", "location", "0,65,0")));
        YamlConfiguration config = new YamlConfiguration(); config.set("christmas-guidance.presentpanic.enabled", true);
        when(game.plugin().getConfig()).thenReturn(config);
        Player player = mock(Player.class); when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getLocation()).thenReturn(new Location(world, 0, 65, 0));
        PresentPanicGame logic = new PresentPanicGame(game);
        Map<UUID, Deque<Present>> carrying = field(logic, "carrying");
        Present red = new Present(Colour.RED, null, false, 0, false);
        carrying.put(player.getUniqueId(), new ArrayDeque<>(List.of(red)));
        Method process = PresentPanicGame.class.getDeclaredMethod("processWrap", Player.class, boolean.class); process.setAccessible(true);
        process.invoke(logic, player, true); process.invoke(logic, player, true);
        assertEquals(red, carrying.get(player.getUniqueId()).peekLast());
        assertTrue(((Map<?, ?>)field(logic, "wrapping")).isEmpty());
        verify(player, times(1)).playSound(any(Location.class), eq("minecraft:block.note_block.bass"), anyFloat(), anyFloat());
        verify(game, never()).addScore(any(), anyInt());
    }
    @Test void guidedDeliveryKeepsPaperOnlyGiftUntilBowIsAddedAndLegacyPartialDeliveryStillWorks() throws Exception {
        GameInstance game = mock(GameInstance.class, RETURNS_DEEP_STUBS);
        World world = mock(World.class); when(game.world()).thenReturn(world);
        YamlConfiguration settings = new YamlConfiguration(); when(game.arena().settings()).thenReturn(settings);
        YamlConfiguration config = new YamlConfiguration(); config.set("christmas-guidance.presentpanic.enabled", true);
        when(game.plugin().getConfig()).thenReturn(config);
        Player player = mock(Player.class); when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getLocation()).thenReturn(new Location(world, 0, 65, 0));
        when(player.getInventory()).thenReturn(mock(org.bukkit.inventory.PlayerInventory.class));
        PresentPanicGame logic = new PresentPanicGame(game);
        Field visuals = PresentPanicGame.class.getDeclaredField("visuals"); visuals.setAccessible(true); visuals.set(logic, mock(ChristmasVisuals.class));
        Map<UUID, Deque<Present>> carrying = field(logic, "carrying");
        Deque<Present> stack = new ArrayDeque<>(List.of(new Present(Colour.RED, Colour.RED, false, 0, false)));
        carrying.put(player.getUniqueId(), stack);
        Method deposit = PresentPanicGame.class.getDeclaredMethod("deposit", Player.class); deposit.setAccessible(true);
        deposit.invoke(logic, player);
        assertEquals(1, stack.size()); verify(game, never()).addScore(any(), anyInt());
        config.set("christmas-guidance.presentpanic.enabled", false);
        try (var ignored = mockConstruction(org.bukkit.inventory.ItemStack.class)) { deposit.invoke(logic, player); }
        assertTrue(stack.isEmpty()); verify(game).addScore(player, 3);
        config.set("christmas-guidance.presentpanic.enabled", true);
        stack.add(new Present(Colour.RED, Colour.RED, false, 0, false)); bowAll(stack);
        try (var ignored = mockConstruction(org.bukkit.inventory.ItemStack.class)) { deposit.invoke(logic, player); }
        assertTrue(stack.isEmpty()); verify(game).addScore(player, 6);
    }
    @Test void wrongTeamBowGivesSpecificFeedbackAndLeavesThePresentUnchanged() throws Exception {
        GameInstance game = mock(GameInstance.class, RETURNS_DEEP_STUBS);
        World world = mock(World.class); when(game.world()).thenReturn(world);
        YamlConfiguration settings = new YamlConfiguration(); when(game.arena().settings()).thenReturn(settings);
        settings.set("markers", List.of(Map.of("key", "pp.bow.blue", "location", "0,65,0"), Map.of("key", "pp.bow.red", "location", "20,65,0")));
        YamlConfiguration config = new YamlConfiguration(); config.set("christmas-guidance.presentpanic.enabled", true);
        when(game.plugin().getConfig()).thenReturn(config);
        Player player = mock(Player.class); when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getLocation()).thenReturn(new Location(world, 0, 65, 0));
        PresentPanicGame logic = new PresentPanicGame(game);
        Map<UUID, Deque<Present>> carrying = field(logic, "carrying");
        Present red = new Present(Colour.RED, Colour.RED, false, 0, false);
        carrying.put(player.getUniqueId(), new ArrayDeque<>(List.of(red)));
        Method process = PresentPanicGame.class.getDeclaredMethod("processWrap", Player.class, boolean.class); process.setAccessible(true);
        process.invoke(logic, player, true);
        assertFalse(carrying.get(player.getUniqueId()).peekLast().bow());
        verify(player).playSound(any(Location.class), eq("minecraft:block.note_block.bass"), anyFloat(), anyFloat());
        verify(player).sendMessage(argThat((net.kyori.adventure.text.Component component) ->
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(component).contains("RED bow, not BLUE")));
    }
    @SuppressWarnings("unchecked") private static <T> T field(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name); field.setAccessible(true); return (T)field.get(target);
    }
}
