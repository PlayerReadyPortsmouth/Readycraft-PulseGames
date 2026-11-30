package uk.co.playerready.pulsegames.games.christmas;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.*;

/** Air-only vanilla beacons in disposable instance worlds. Never modifies the map template.
 * Round/disable restores snapshots; WorldService.purgeLeftovers removes crashed clones on boot. */
final class TreeBeacon implements AutoCloseable {
    private record Change(Block block, BlockData before, Material placed) {}
    private record Beam(Location target, List<Change> changes) {}
    private record Lease(String tree, int expires) {}
    private final Map<String, Beam> beams = new HashMap<>();
    private final Map<UUID, Lease> owners = new HashMap<>();
    private final World world;
    private final boolean disposable;

    TreeBeacon(World world, boolean disposable) { this.world = world; this.disposable = disposable; }
    void rob(UUID owner, String tree, Location at, int expires) {
        Lease previous = owners.get(owner);
        if (previous != null && !previous.tree.equals(tree)) remove(owner);
        if (!beams.containsKey(tree)) {
            Beam beam = place(at);
            if (beam == null) beam = new Beam(at.clone(), List.of());
            beams.put(tree, beam);
        }
        owners.put(owner, new Lease(tree, expires));
    }
    void expire(int tick) {
        for (var owner : new ArrayList<>(owners.entrySet())) if (tick >= owner.getValue().expires) remove(owner.getKey());
    }
    void remove(UUID owner) {
        Lease lease = owners.remove(owner);
        if (lease != null && owners.values().stream().noneMatch(value -> value.tree.equals(lease.tree))) {
            Beam beam = beams.remove(lease.tree);
            if (beam != null) restore(beam.changes);
        }
    }
    int size() { return beams.size(); }
    Location nearest(Location from) {
        return beams.values().stream().map(Beam::target).filter(at -> at.getWorld() == from.getWorld())
                .min(Comparator.comparingDouble(from::distanceSquared)).map(Location::clone).orElse(null);
    }
    String treeName(Location at) {
        return beams.entrySet().stream().filter(e -> e.getValue().target.equals(at))
                .map(e -> e.getKey().substring("gh.tree.".length())).findFirst().orElse("tree");
    }
    void particles() {
        // Immediate alarm while the vanilla beacon activates, also a safe fallback for obstructed maps.
        for (Beam beam : beams.values()) for (int dy = 1; dy <= 36; dy += 2)
            world.spawnParticle(Particle.DUST, beam.target.clone().add(0, dy, 0), 1, 0, 0, 0, 0,
                    new Particle.DustOptions(Color.RED, 1.5f));
    }
    private Beam place(Location target) {
        if (!disposable || target.getWorld() != world || world.getEnvironment() != World.Environment.NORMAL) return null;
        int x = target.getBlockX(), z = target.getBlockZ(), y = target.getBlockY() + 5;
        // Above the canopy/roof, including nearby decorative branches. Sky must remain clear.
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
            y = Math.max(y, world.getHighestBlockYAt(x + dx, z + dz, HeightMap.WORLD_SURFACE) + 2);
        if (y + 2 >= world.getMaxHeight()) return null;
        Map<Block, Material> planned = new LinkedHashMap<>();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            planned.put(world.getBlockAt(x + dx, y, z + dz), Material.IRON_BLOCK);
        planned.put(world.getBlockAt(x, y + 1, z), Material.BEACON);
        planned.put(world.getBlockAt(x, y + 2, z), Material.RED_STAINED_GLASS);
        if (planned.keySet().stream().anyMatch(block -> {
            Material type = block.getType();
            return type != Material.AIR && type != Material.CAVE_AIR && type != Material.VOID_AIR;
        })) return null;
        List<Change> changed = new ArrayList<>();
        try {
            for (var entry : planned.entrySet()) {
                Block block = entry.getKey();
                changed.add(new Change(block, block.getBlockData().clone(), entry.getValue()));
                block.setType(entry.getValue(), false);
            }
            return new Beam(target.clone(), changed);
        } catch (RuntimeException failure) { restore(changed); throw failure; }
    }
    private static void restore(List<Change> changed) {
        for (int i = changed.size() - 1; i >= 0; i--) {
            Change change = changed.get(i);
            // Do not erase somebody else's replacement if the world changed meanwhile.
            if (change.block.getType() == change.placed) change.block.setBlockData(change.before, false);
        }
    }
    @Override public void close() {
        beams.values().forEach(beam -> restore(beam.changes)); beams.clear(); owners.clear();
    }
}
