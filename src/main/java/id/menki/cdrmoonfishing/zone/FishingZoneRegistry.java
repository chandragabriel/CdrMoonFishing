package id.menki.cdrmoonfishing.zone;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class FishingZoneRegistry {
    private final JavaPlugin plugin;
    private List<FishingZone> zones = List.of();

    public FishingZoneRegistry(JavaPlugin plugin) { this.plugin = plugin; }

    /** Replace a valid snapshot only; malformed YAML retains last known rules. */
    public void reload() {
        File file = new File(plugin.getDataFolder(), "zones.yml");
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException ex) {
            plugin.getLogger().warning("zones.yml could not load; retaining previous habitat rules: " + ex.getMessage());
            return;
        }
        ConfigurationSection root = yaml.getConfigurationSection("zones");
        if (root == null) {
            plugin.getLogger().warning("zones.yml has no zones section; retaining previous habitat rules.");
            return;
        }
        List<FishingZone> next = new ArrayList<>();
        for (String rawId : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(rawId);
            if (section == null || !section.getBoolean("enabled", true)) continue;
            String id = rawId.toLowerCase(Locale.ROOT);
            if (!id.matches("[a-z0-9_-]+") || id.equals(FishingZone.FALLBACK_ID)
                    || next.stream().anyMatch(zone -> zone.id().equals(id))) {
                plugin.getLogger().warning("Invalid, reserved or duplicate zone ID: " + rawId);
                continue;
            }
            try {
                // A mistyped scalar must not accidentally produce an unrestricted zone.
                for (String key : List.of("worlds", "biomes")) {
                    if (section.contains(key) && !section.isList(key))
                        throw new IllegalArgumentException(key + " must be a list");
                }
                for (String key : List.of("priority", "min-depth", "max-depth", "min-x", "max-x", "min-z", "max-z")) {
                    if (section.contains(key) && !section.isInt(key))
                        throw new IllegalArgumentException(key + " must be an integer");
                }
                next.add(new FishingZone(id, section.getString("display-name", id),
                        section.getString("description", ""), section.getInt("priority", 0),
                        section.getStringList("worlds"), section.getStringList("biomes"),
                        section.getInt("min-depth", 0), section.getInt("max-depth", 64),
                        section.getInt("min-x", Integer.MIN_VALUE), section.getInt("max-x", Integer.MAX_VALUE),
                        section.getInt("min-z", Integer.MIN_VALUE), section.getInt("max-z", Integer.MAX_VALUE)));
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Skipping zone " + id + ": " + ex.getMessage());
            }
        }
        next.sort(Comparator.comparingInt(FishingZone::priority).reversed().thenComparing(FishingZone::id));
        zones = List.copyOf(next);
        plugin.getLogger().info("Loaded " + zones.size() + " fishing habitats plus general waters.");
    }

    public FishingZone resolve(Location hook, String biome, int depth) {
        if (hook == null || hook.getWorld() == null) return FishingZone.FALLBACK;
        return FishingZone.resolve(zones, hook.getWorld().getName(), biome, hook.getBlockX(), hook.getBlockZ(), depth);
    }

    public List<FishingZone> zones() {
        List<FishingZone> all = new ArrayList<>(zones);
        all.add(FishingZone.FALLBACK);
        return List.copyOf(all);
    }

    public FishingZone get(String id) {
        if (FishingZone.FALLBACK_ID.equalsIgnoreCase(id)) return FishingZone.FALLBACK;
        return zones.stream().filter(zone -> zone.id().equalsIgnoreCase(id)).findFirst().orElse(null);
    }
}
