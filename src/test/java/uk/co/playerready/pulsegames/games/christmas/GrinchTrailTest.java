package uk.co.playerready.pulsegames.games.christmas;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.Snow;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.VoxelShape;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrinchTrailTest {
    private World floor(double height) {
        World world = mock(World.class);
        when(world.getMinHeight()).thenReturn(-64); when(world.getMaxHeight()).thenReturn(320);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> {
            int x = call.getArgument(0), y = call.getArgument(1), z = call.getArgument(2);
            Block block = mock(Block.class); when(block.getX()).thenReturn(x); when(block.getY()).thenReturn(y); when(block.getZ()).thenReturn(z);
            VoxelShape shape = mock(VoxelShape.class);
            when(block.getCollisionShape()).thenReturn(shape);
            when(shape.getBoundingBoxes()).thenReturn(y == 64 && height > 0 ? List.of(new BoundingBox(0, 0, 0, 1, height, 1)) : List.of());
            return block;
        });
        when(world.getBlockAt(any(Location.class))).thenAnswer(call -> {
            Location at = call.getArgument(0); return world.getBlockAt(at.getBlockX(), at.getBlockY(), at.getBlockZ());
        });
        return world;
    }
    @Test void solesSitAboveCollisionTopOfFullBlockSlabsSnowAndCarpet() {
        for (double height : new double[]{1, .5, .125, .0625, .875}) {
            World world = floor(height);
            Location result = GrinchTrail.surface(new Location(world, .5, 64 + height, .5));
            assertNotNull(result, "height " + height);
            assertEquals(64 + height + GrinchTrail.LIFT, result.getY(), .00001);
        }
    }
    @Test void thinSnowIsAboveItsVisualTopDespiteLowerOrEmptyCollision() {
        for (int layers : new int[]{1, 2, 4, 8}) {
            World world = floor((layers - 1) / 8.0);
            Block snowBlock = world.getBlockAt(0, 64, 0); Snow snow = mock(Snow.class);
            when(snow.getLayers()).thenReturn(layers); when(snowBlock.getBlockData()).thenReturn(snow);
            when(world.getBlockAt(0, 64, 0)).thenReturn(snowBlock);
            if (layers == 1) {
                VoxelShape below = mock(VoxelShape.class); when(below.getBoundingBoxes()).thenReturn(List.of(new BoundingBox(0, 0, 0, 1, 1, 1)));
                Block support = world.getBlockAt(0, 63, 0); when(support.getCollisionShape()).thenReturn(below); when(world.getBlockAt(0, 63, 0)).thenReturn(support);
            }
            Location floor = GrinchTrail.surface(new Location(world, .5, 64 + (layers - 1) / 8.0, .5));
            assertNotNull(floor); assertEquals(64 + layers / 8.0 + GrinchTrail.LIFT, floor.getY(), .00001);
        }
    }
    @Test void airborneOrInsideWallDoesNotCreateFootprint() {
        World world = floor(1);
        assertNull(GrinchTrail.surface(new Location(world, .5, 66, .5)));
        assertNull(GrinchTrail.surface(new Location(world, .5, 64.5, .5)));
    }
    @Test void liquidAndWaterloggedSupportDoNotCreateFootprint() {
        World world = floor(1); Block wet = mock(Block.class);
        when(wet.isLiquid()).thenReturn(true); when(world.getBlockAt(0, 65, 0)).thenReturn(wet);
        assertNull(GrinchTrail.surface(new Location(world, .5, 65, .5)));
        Block submerged = mock(Block.class); Waterlogged data = mock(Waterlogged.class);
        when(data.isWaterlogged()).thenReturn(true); when(submerged.getBlockData()).thenReturn(data);
        when(world.getBlockAt(0, 65, 0)).thenReturn(submerged);
        assertNull(GrinchTrail.surface(new Location(world, .5, 65, .5)));
    }
    @Test void shapeRotatesWithTravelAndFadeOnlyReducesNearEnd() {
        Location forward = new Location(null, 0, 0, 0, 0, 0);
        Location right = new Location(null, 0, 0, 0, 90, 0);
        assertTrue(GrinchTrail.points(forward, 1).get(1).getZ() > 0);
        assertTrue(GrinchTrail.points(right, 1).get(1).getX() < 0);
        assertEquals(1, GrinchTrail.fade(0, 100, 40));
        assertEquals(.5, GrinchTrail.fade(0, 100, 80), .001);
        assertEquals(0, GrinchTrail.fade(0, 100, 100));
    }
    @Test void relativeDirectionsFollowPlayersYaw() {
        Location south = new Location(null, 0, 0, 0, 0, 0);
        assertEquals("AHEAD ^", GrinchTrail.bearing(south, new Location(null, 0, 0, 20)));
        assertEquals("RIGHT >", GrinchTrail.bearing(south, new Location(null, -20, 0, 0)));
        assertEquals("LEFT <", GrinchTrail.bearing(south, new Location(null, 20, 0, 0)));
        assertEquals("BEHIND v", GrinchTrail.bearing(south, new Location(null, 0, 0, -20)));
        south.setYaw(90);
        assertEquals("AHEAD ^", GrinchTrail.bearing(south, new Location(null, -20, 0, 0)));
    }
}
