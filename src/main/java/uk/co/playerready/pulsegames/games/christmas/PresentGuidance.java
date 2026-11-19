package uk.co.playerready.pulsegames.games.christmas;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import uk.co.playerready.pulsegames.core.game.GameInstance;
import uk.co.playerready.pulsegames.core.seasonal.ChristmasMarkers;
import uk.co.playerready.pulsegames.core.util.Text;

import java.time.Duration;
import java.util.*;

import static uk.co.playerready.pulsegames.games.christmas.PresentRules.*;

/** Vanilla items, armour-stand names and private dust particles survive Geyser translation. */
public final class PresentGuidance implements AutoCloseable {
    private static final String CONFIG = "christmas-guidance.presentpanic.";
    private static final List<String> TEAMS = List.of("red", "blue", "green", "gold");
    private final GameInstance game;
    private final ChristmasMarkers markers;
    private final List<ArmorStand> labels = new ArrayList<>();
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Set<UUID> visible = new HashSet<>();

    PresentGuidance(GameInstance game, ChristmasMarkers markers) { this.game = game; this.markers = markers; }
    static boolean enabled(GameInstance game, Player player) {
        if (player.hasMetadata("NPC") || !game.plugin().getConfig().getBoolean(CONFIG + "enabled", false)) return false;
        List<String> allowed = game.plugin().getConfig().getStringList(CONFIG + "canary-players");
        return allowed.isEmpty() || allowed.contains(player.getUniqueId().toString());
    }
    public static void howToPlay(Player player) {
        player.showTitle(Title.title(Text.mm("<gold>Present Panic"), Text.mm("<yellow>Grab → Paper → Bow → Sleigh"),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(4), Duration.ofMillis(500))));
        player.sendMessage(Text.mm("<gold><bold>HOW TO PLAY — PRESENT PANIC</bold>\n<white>1. Walk up to a conveyor toy to pick it up.\n<white>2. Read your order slip: TOY → named PAPER → your team's BOW.\n<white>3. Follow the arrow and sparkling outline. Sneak, or use a carried toy to toggle wrapping.\n<white>4. Add your team's bow, then walk to your team's sleigh.\n<gray>Paper colour matches the toy. Bows use your team's colour. Names and symbols work without colour vision.\n<yellow>Snowball: blaze rod · Change role: iron nugget · Help: /play help"));
    }
    static String name(Colour colour) { return colour.name(); }
    static String tag(Colour colour) { return switch (colour) { case RED -> "red"; case GREEN -> "green"; case BLUE -> "aqua"; case GOLD -> "gold"; }; }
    static String symbol(Colour colour) { return switch (colour) { case RED -> "■"; case GREEN -> "◆"; case BLUE -> "●"; case GOLD -> "★"; }; }
    static String swatch(Colour colour) { return "<" + tag(colour) + ">" + symbol(colour) + " " + name(colour); }
    static Material block(Colour colour) { return switch (colour) { case RED -> Material.RED_WOOL; case GREEN -> Material.GREEN_WOOL; case BLUE -> Material.BLUE_WOOL; case GOLD -> Material.YELLOW_WOOL; }; }
    static Material dye(Colour colour) { return switch (colour) { case RED -> Material.RED_DYE; case GREEN -> Material.GREEN_DYE; case BLUE -> Material.BLUE_DYE; case GOLD -> Material.YELLOW_DYE; }; }
    static Colour bow(int team) { return Colour.valueOf(TEAMS.get(Math.floorMod(team, 4)).toUpperCase(Locale.ROOT)); }
    static String recipe(Present present, Colour bow) {
        return swatch(present.toy()) + " toy <white>→ " + swatch(present.toy()) + " paper <white>→ " + swatch(bow) + " bow";
    }
    /** A rival's ribbon is not the receiving team's required bow. Legacy pickups keep their old rule. */
    static Present pickedUp(Present present, int team, boolean guided) {
        Present moved = present.pickedUp(team);
        return guided && present.lastTeam() >= 0 && present.lastTeam() != team
                ? new Present(moved.toy(), moved.paper(), false, moved.lastTeam(), moved.stolen()) : moved;
    }
    static Present nextPaper(Deque<Present> stack) {
        for (var it = stack.descendingIterator(); it.hasNext();) { Present p = it.next(); if (p.paper() != p.toy()) return p; }
        return null;
    }
    static Present order(Deque<Present> stack) {
        Present next = nextPaper(stack); if (next != null) return next;
        for (var it = stack.descendingIterator(); it.hasNext();) { Present p = it.next(); if (!p.bow()) return p; }
        return stack.peekLast();
    }
    static void wrapOrder(Deque<Present> stack, Colour paper) {
        List<Present> list = new ArrayList<>(stack);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).paper() != list.get(i).toy()) {
            list.set(i, list.get(i).wrap(paper)); stack.clear(); stack.addAll(list); return;
        }
    }
    static String completion(Present present, Colour bow) {
        return (present.paper() == present.toy() ? "<green>✔ " : "<yellow>✘ ") + name(present.toy()) + " paper <gray>| "
                + (present.bow() ? "<green>✔ " : "<yellow>✘ ") + name(bow) + " bow";
    }
    static ItemStack card(Material material, String title, List<String> lore) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> { meta.displayName(Text.mm(title)); meta.lore(lore.stream().map(Text::mm).toList()); }); return item;
    }
    static String direction(Location from, Location to) {
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        if (dx * dx + dz * dz < 4) return "HERE";
        double bearing = Math.toDegrees(Math.atan2(-dx, dz));
        int octant = Math.floorMod((int)Math.floor((bearing - from.getYaw() + 22.5) / 45), 8);
        return new String[]{"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"}[octant];
    }
    void update(Player player, Deque<Present> stack, int team, Location target, String step, int seconds, boolean busy) {
        if (!enabled(game, player)) { remove(player); return; }
        if (labels.isEmpty()) createLabels();
        if (visible.add(player.getUniqueId())) for (ArmorStand label : labels) player.showEntity(game.plugin(), label);
        Present order = order(stack);
        String heading = order == null ? "<yellow>Grab a present from a conveyor" : recipe(order, bow(team));
        BossBar bar = bars.computeIfAbsent(player.getUniqueId(), ignored -> {
            BossBar made = BossBar.bossBar(Text.mm(heading), 1, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS); player.showBossBar(made); return made;
        });
        bar.name(Text.mm(heading + " <gray>| " + seconds + "s"));
        bar.progress(Math.max(0f, Math.min(1f, seconds / (float)Math.max(1, game.arena().settings().getInt("time-limit", 300)))));
        if (target == null || target.getWorld() != player.getWorld()) return;
        if (!busy) player.sendActionBar(Text.mm("<yellow>" + step + " <white>" + direction(player.getLocation(), target) + " "
                + (int)Math.ceil(player.getLocation().distance(target)) + "m"));
        Colour colour = order != null && nextPaper(stack) != null ? order.toy() : bow(team);
        Color rgb = switch (colour) { case RED -> Color.RED; case GREEN -> Color.LIME; case BLUE -> Color.AQUA; case GOLD -> Color.YELLOW; };
        Particle.DustOptions dust = new Particle.DustOptions(rgb, 1.25f);
        // Only this player's next station sparkles. Other stations keep neutral labels.
        for (int n = 0; n < 16; n++) {
            double angle = n * Math.PI / 8;
            player.spawnParticle(Particle.DUST, target.clone().add(Math.cos(angle) * 1.2, .25, Math.sin(angle) * 1.2), 1, 0, 0, 0, 0, dust);
        }
        for (int y = 1; y <= 7; y++) player.spawnParticle(Particle.HAPPY_VILLAGER, target.clone().add(0, y, 0), 1, .12, .1, .12, 0);
        VectorTrail.draw(player, target, dust);
    }
    private void createLabels() {
        for (String station : markers.keys("pp.wrap.")) {
            Colour colour = Colour.valueOf(station.split("\\.")[2].toUpperCase(Locale.ROOT));
            label(markers.point(station), "<gray>" + symbol(colour) + " " + name(colour) + " PAPER · sneak / use toy", block(colour));
        }
        for (String team : TEAMS) {
            Colour colour = Colour.valueOf(team.toUpperCase(Locale.ROOT));
            label(markers.point("pp.bow." + team), "<gray>" + symbol(colour) + " " + name(colour) + " BOW · " + team.toUpperCase(Locale.ROOT) + " TEAM", dye(colour));
            label(markers.point("pp.sleigh." + team), "<gray>" + symbol(colour) + " " + name(colour) + " SLEIGH · deliver here", Material.MINECART);
        }
        for (int belt = 1; belt <= 2; belt++) label(markers.point("pp.belt." + belt + ".feed"), "<white>TOY PICKUP · walk close", Material.CHEST);
    }
    private void label(Location at, String text, Material icon) {
        if (at == null || at.getWorld() == null || labels.size() >= 48 || at.getWorld().getEntities().size() >= ChristmasVisuals.WORLD_LIMIT) return;
        ArmorStand label = at.getWorld().spawn(at.clone().add(0, 1.1, 0), ArmorStand.class, entity -> {
            entity.setVisible(false); entity.setGravity(false); entity.setMarker(true); entity.setSmall(true);
            entity.setInvulnerable(true); entity.setPersistent(false); entity.setVisibleByDefault(false);
            entity.customName(Text.mm(text)); entity.setCustomNameVisible(true);
            entity.getEquipment().setHelmet(new ItemStack(icon));
        }); labels.add(label);
    }
    void remove(Player player) {
        BossBar bar = bars.remove(player.getUniqueId()); if (bar != null) player.hideBossBar(bar);
        if (visible.remove(player.getUniqueId())) for (ArmorStand label : labels) player.hideEntity(game.plugin(), label);
    }
    @Override public void close() {
        for (Player player : game.players()) remove(player);
        labels.forEach(ArmorStand::remove); labels.clear(); bars.clear(); visible.clear();
    }
    private static final class VectorTrail {
        static void draw(Player player, Location target, Particle.DustOptions dust) {
            Location from = player.getLocation().clone().add(0, .4, 0);
            var delta = target.toVector().subtract(from.toVector());
            double length = delta.length(); if (length < 2) return;
            delta.normalize();
            for (double distance = 1; distance <= Math.min(8, length); distance += 1)
                player.spawnParticle(Particle.DUST, from.clone().add(delta.clone().multiply(distance)), 1, 0, 0, 0, 0, dust);
        }
    }
}
