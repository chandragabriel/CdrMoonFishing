package id.menki.cdrmoonfishing.fishing;

import org.bukkit.configuration.ConfigurationSection;
import java.util.List;

public record WorldRules(String mode, List<String> enabled, List<String> disabled) {
    public static WorldRules read(ConfigurationSection config) {
        return new WorldRules(config.getString("worlds.mode", "BLACKLIST"),
                config.getStringList("worlds.enabled"), config.getStringList("worlds.disabled"));
    }

    public boolean allows(String world) {
        if (world == null || world.isBlank() || disabled.stream().anyMatch(world::equalsIgnoreCase)) return false;
        return mode.equalsIgnoreCase("BLACKLIST") || (mode.equalsIgnoreCase("WHITELIST")
                && enabled.stream().anyMatch(world::equalsIgnoreCase));
    }
}
