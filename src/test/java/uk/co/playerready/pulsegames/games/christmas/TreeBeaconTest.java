package uk.co.playerready.pulsegames.games.christmas;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TreeBeaconTest {
    final World world = mock(World.class);
    final Map<String, Block> blocks = new HashMap<>();
    TreeBeaconTest() {
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        when(world.getMaxHeight()).thenReturn(320);
        when(world.getHighestBlockYAt(anyInt(), anyInt(), any())).thenReturn(70);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> block(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
    }
    Block block(int x, int y, int z) {
        return blocks.computeIfAbsent(x + ":" + y + ":" + z, key -> {
            Block block = mock(Block.class); Material[] current = {Material.AIR};
            BlockData data = mock(BlockData.class); when(data.clone()).thenReturn(data);
            when(block.getType()).thenAnswer(call -> current[0]); when(block.getBlockData()).thenReturn(data);
            doAnswer(call -> { current[0] = call.getArgument(0); return null; }).when(block).setType(any(), eq(false));
            doAnswer(call -> { current[0] = Material.AIR; return null; }).when(block).setBlockData(any(), eq(false));
            return block;
        });
    }
    long count(Material material) { return blocks.values().stream().filter(block -> block.getType() == material).count(); }
    @Test void realBeaconUsesAirOnlyAndRestoresOnClose() {
        TreeBeacon beam = new TreeBeacon(world, true);
        beam.rob(UUID.randomUUID(), "gh.tree.1", new Location(world, 0, 65, 0), 100);
        assertEquals(9, count(Material.IRON_BLOCK)); assertEquals(1, count(Material.BEACON)); assertEquals(1, count(Material.RED_STAINED_GLASS));
        beam.close(); assertEquals(0, beam.size()); assertEquals(0, count(Material.IRON_BLOCK)); assertEquals(0, count(Material.BEACON));
    }
    @Test void sharedTreeStaysUntilLastGrinchLeaseExpires() {
        TreeBeacon beam = new TreeBeacon(world, true); UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        Location tree = new Location(world, 0, 65, 0);
        beam.rob(first, "gh.tree.1", tree, 50); beam.rob(second, "gh.tree.1", tree, 100);
        beam.expire(50); assertEquals(1, beam.size()); assertEquals(1, count(Material.BEACON));
        beam.expire(100); assertEquals(0, beam.size()); assertEquals(0, count(Material.BEACON));
    }
    @Test void movingTargetsCleansPreviousAndNeverErasesAnotherReplacement() {
        TreeBeacon beam = new TreeBeacon(world, true); UUID owner = UUID.randomUUID();
        beam.rob(owner, "gh.tree.1", new Location(world, 0, 65, 0), 50);
        block(0, 73, 0).setType(Material.DIAMOND_BLOCK, false);
        beam.rob(owner, "gh.tree.2", new Location(world, 20, 65, 0), 100);
        assertEquals(Material.DIAMOND_BLOCK, block(0, 73, 0).getType());
        assertEquals(1, beam.size()); beam.remove(owner); assertEquals(0, count(Material.BEACON));
    }
    @Test void obstructionAndNonDisposableWorldUseParticleFallbackWithoutBlockWrites() {
        TreeBeacon refused = new TreeBeacon(world, false);
        refused.rob(UUID.randomUUID(), "gh.tree.1", new Location(world, 0, 65, 0), 50);
        assertTrue(blocks.isEmpty()); assertEquals(1, refused.size());
        block(0, 72, 0).setType(Material.CHEST, false);
        TreeBeacon obstructed = new TreeBeacon(world, true);
        obstructed.rob(UUID.randomUUID(), "gh.tree.2", new Location(world, 0, 65, 0), 50);
        assertEquals(0, count(Material.BEACON)); assertEquals(Material.CHEST, block(0, 72, 0).getType());
    }
}
