package uk.co.playerready.pulsenetwork;

import java.util.*;

/** Independent, reloadable availability.properties; no bridge secret or backend chat access. */
record AvailabilityConfig(boolean enabled, Set<String> servers, Map<String, String> names, Set<UUID> canaries,
                          int pollSeconds, int timeoutSeconds, int outageSeconds, int recoverySeconds, int cooldownSeconds,
                          String message, String button, String hover, String bedrock) {
    static AvailabilityConfig parse(Properties p) {
        var servers = new LinkedHashSet<String>();
        for (String name : p.getProperty("servers", "").split(",")) if (!name.isBlank()) {
            name = name.trim();
            if (!Wire.id(name)) throw new IllegalArgumentException("Invalid availability server");
            servers.add(name);
        }
        var names = new HashMap<String, String>();
        for (String server : servers) names.put(server, text(p, "name." + server,
                Character.toUpperCase(server.charAt(0)) + server.substring(1)));
        var canaries = new HashSet<UUID>();
        for (String id : p.getProperty("canary-players", "").split(",")) if (!id.isBlank()) canaries.add(UUID.fromString(id.trim()));
        return new AvailabilityConfig(Boolean.parseBoolean(p.getProperty("enabled", "false")), Set.copyOf(servers), Map.copyOf(names), Set.copyOf(canaries),
                number(p, "poll-seconds", 5, 1, 60), number(p, "timeout-seconds", 3, 1, 15),
                number(p, "outage-seconds", 15, 5, 3600), number(p, "recovery-seconds", 10, 1, 120),
                number(p, "cooldown-seconds", 300, 30, 86400),
                text(p, "message", "✔ {name} is back online!"), text(p, "button", "[Click to join]"),
                text(p, "hover", "Join {name}: {command}"), text(p, "bedrock", "Type {command}"));
    }
    private static int number(Properties p, String key, int fallback, int min, int max) {
        int value = Integer.parseInt(p.getProperty(key, Integer.toString(fallback)));
        if (value < min || value > max) throw new IllegalArgumentException("Invalid availability " + key);
        return value;
    }
    private static String text(Properties p, String key, String fallback) {
        String value = p.getProperty(key, fallback);
        if (value.isBlank() || value.length() > 300 || value.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Invalid availability " + key);
        return value;
    }
    String expand(String template, String server) {
        return template.replace("{name}", names.getOrDefault(server, server)).replace("{command}", "/server " + server);
    }
}
