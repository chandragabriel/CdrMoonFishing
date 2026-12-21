package id.menki.cdrmoonfishing.zone;

import java.util.List;
import java.util.Locale;

/** Immutable habitat rules, independent of Bukkit so matching can be tested. */
public record FishingZone(String id, String displayName, String description, int priority,
                          List<String> worlds, List<String> biomes,
                          int minDepth, int maxDepth, int minX, int maxX, int minZ, int maxZ) {
    public static final String FALLBACK_ID = "wild_waters";
    public static final FishingZone FALLBACK = new FishingZone(FALLBACK_ID, "Perairan Umum",
            "Habitat umum; ikan tanpa syarat zona tetap dapat tertangkap.", Integer.MIN_VALUE,
            List.of("*"), List.of("*"), 0, 64, Integer.MIN_VALUE, Integer.MAX_VALUE,
            Integer.MIN_VALUE, Integer.MAX_VALUE);

    public FishingZone {
        if (id == null || id.isBlank() || minDepth < 0 || maxDepth < minDepth
                || maxDepth > 64 || minX > maxX || minZ > maxZ) throw new IllegalArgumentException("Invalid zone: " + id);
        id = id.toLowerCase(Locale.ROOT);
        worlds = List.copyOf(worlds);
        biomes = List.copyOf(biomes);
    }

    public boolean matches(String world, String biome, int x, int z, int depth) {
        if (world == null || biome == null) return false;
        return depth >= minDepth && depth <= maxDepth && x >= minX && x <= maxX && z >= minZ && z <= maxZ
                && (worlds.isEmpty() || worlds.stream().anyMatch(w -> w.equals("*") || w.equalsIgnoreCase(world)))
                && (biomes.isEmpty() || biomes.stream().anyMatch(b -> matchesBiome(b, biome)));
    }

    /**
     * A legacy bare biome (river) refers to the vanilla key minecraft:river;
     * explicit custom namespace entries must match exactly.
     */
    public static boolean matchesBiome(String configured, String actual) {
        if (configured == null || actual == null) return false;
        if (configured.equals("*")) return true;
        return biomeKey(configured).equals(biomeKey(actual));
    }

    public static String biomeKey(String biome) {
        String key = biome.trim().toLowerCase(Locale.ROOT);
        return key.contains(":") ? key : "minecraft:" + key;
    }

    public static boolean allows(List<String> required, String zoneId) {
        return required == null || required.isEmpty() || required.contains("*")
                || (zoneId != null && required.stream().anyMatch(id -> id.equalsIgnoreCase(zoneId)));
    }

    /** Higher priority wins; equal priorities are resolved by stable lexical ID. */
    public static FishingZone resolve(List<FishingZone> zones, String world, String biome, int x, int z, int depth) {
        return zones.stream().filter(zone -> zone.matches(world, biome, x, z, depth))
                .sorted(java.util.Comparator.comparingInt(FishingZone::priority).reversed()
                        .thenComparing(FishingZone::id)).findFirst().orElse(FALLBACK);
    }

    public boolean bounded() {
        return minX != Integer.MIN_VALUE || maxX != Integer.MAX_VALUE
                || minZ != Integer.MIN_VALUE || maxZ != Integer.MAX_VALUE;
    }
}
