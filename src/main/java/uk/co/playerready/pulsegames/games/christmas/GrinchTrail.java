package uk.co.playerready.pulsegames.games.christmas;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.Snow;
import org.bukkit.util.BoundingBox;

import java.util.List;

/** Vanilla dust soles work through Geyser without an item-display/resource-pack translation. */
final class GrinchTrail {
    private GrinchTrail() {}
    static final double LIFT = 0.09;
    // Toe is +forward; a narrower heel makes the walking direction legible.
    private static final double[][] SOLE = {{-.10,.20},{0,.24},{.10,.20},{-.08,.04},{.08,.04},{0,-.16}};

    static Location surface(Location feet) {
        World world = feet.getWorld();
        if (world == null) return null;
        int x = feet.getBlockX(), z = feet.getBlockZ();
        double top = Double.NEGATIVE_INFINITY;
        for (int y = feet.getBlockY() + 1; y >= feet.getBlockY() - 1; y--) {
            if (y < world.getMinHeight() || y >= world.getMaxHeight()) continue;
            Block block = world.getBlockAt(x, y, z);
            if (wet(block)) return null;
            // VoxelShape boxes are block-local, unlike Block.getBoundingBox().
            for (BoundingBox box : block.getCollisionShape().getBoundingBoxes()) {
                double height = y + box.getMaxY();
                if (feet.getX() >= x + box.getMinX() && feet.getX() < x + box.getMaxX()
                        && feet.getZ() >= z + box.getMinZ() && feet.getZ() < z + box.getMaxZ()
                        && height <= feet.getY() + .15 && height >= feet.getY() - .30) top = Math.max(top, height);
            }
        }
        if (!Double.isFinite(top)) return null;
        // Snow's visible top is one eighth higher than its collision top (one layer has no collision).
        // Keep the sole above the rendered snow as well as above the walkable support.
        Block covering = world.getBlockAt(x, (int)Math.floor(top + .00001), z);
        if (covering.getBlockData() instanceof Snow snow) top = Math.max(top, covering.getY() + snow.getLayers() / 8.0);
        Location result = feet.clone(); result.setY(top + LIFT); result.setPitch(0);
        if (!clear(result) || !clear(result.clone().add(0, .5, 0))) return null;
        return result;
    }
    private static boolean wet(Block block) {
        return block.isLiquid() || block.getBlockData() instanceof Waterlogged data && data.isWaterlogged();
    }
    private static boolean clear(Location at) {
        Block block = at.getBlock();
        if (wet(block)) return false;
        double x = at.getX() - block.getX(), y = at.getY() - block.getY(), z = at.getZ() - block.getZ();
        return block.getCollisionShape().getBoundingBoxes().stream().noneMatch(box -> box.contains(x, y, z));
    }
    static String bearing(Location from, Location to) {
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        double desired = Math.toDegrees(Math.atan2(-dx, dz));
        int sector = Math.floorMod((int)Math.round((desired - from.getYaw()) / 45), 8);
        return switch (sector) { case 0 -> "AHEAD ^"; case 1 -> "AHEAD-RIGHT"; case 2 -> "RIGHT >";
            case 3 -> "BACK-RIGHT"; case 4 -> "BEHIND v"; case 5 -> "BACK-LEFT"; case 6 -> "LEFT <"; default -> "AHEAD-LEFT"; };
    }
    static float fade(int made, int expires, int tick) {
        return Math.max(0, Math.min(1, (expires - tick) / Math.max(1f, (expires - made) * .4f)));
    }
    static List<Location> points(Location at, float scale) {
        double yaw = Math.toRadians(at.getYaw()), forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        return java.util.Arrays.stream(SOLE).map(p -> at.clone().add(
                (p[0] * forwardZ + p[1] * forwardX) * scale, 0,
                (-p[0] * forwardX + p[1] * forwardZ) * scale)).toList();
    }
    static boolean render(Location at, float scale, float fade) {
        // Recheck surfaces so trails vanish beneath a newly placed block or fluid.
        Location floor = surface(at.clone().subtract(0, LIFT, 0));
        if (floor == null || Math.abs(floor.getY() - at.getY()) > .02) return false;
        Color colour = Color.fromRGB((int)(160 - 110 * fade), (int)(170 + 60 * fade), (int)(160 - 110 * fade));
        Particle.DustOptions dust = new Particle.DustOptions(colour, .35f * Math.max(.35f, fade));
        boolean visible = false;
        for (Location point : points(at, scale)) {
            Location support = surface(point.clone().subtract(0, LIFT, 0));
            if (support != null && Math.abs(support.getY() - at.getY()) < .02) {
                at.getWorld().spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, dust);
                visible = true;
            }
        }
        return visible;
    }
}
