package id.menki.cdrmoonfishing.zone;

import java.util.List;

/** No Minecraft server or external test dependencies needed for these rule checks. */
public final class FishingZoneChecks {
    private static int checks;

    private static void check(boolean value, String what) {
        if (!value) throw new AssertionError(what);
        checks++;
    }

    private static FishingZone zone(String id, int priority, List<String> worlds, List<String> biomes,
                                    int minDepth, int maxDepth, int minX, int maxX, int minZ, int maxZ) {
        return new FishingZone(id, id, "", priority, worlds, biomes, minDepth, maxDepth, minX, maxX, minZ, maxZ);
    }

    public static void main(String[] args) {
        FishingZone coast = zone("coast", 50, List.of("*"), List.of("deep_ocean"), 1, 64, -100, 100, -100, 100);
        FishingZone deep = zone("deep", 90, List.of("aruvale"), List.of("minecraft:deep_ocean"), 18, 64, -50, 50, -50, 50);
        FishingZone tie = zone("aaa", 90, List.of("aruvale"), List.of("deep_ocean"), 18, 64, -50, 50, -50, 50);
        check(FishingZone.resolve(List.of(coast, deep), "aruvale", "minecraft:deep_ocean", 0, 0, 20).id().equals("deep"), "higher priority");
        check(FishingZone.resolve(List.of(deep, coast), "aruvale", "minecraft:deep_ocean", 0, 0, 17).id().equals("coast"), "depth lower bound");
        check(FishingZone.resolve(List.of(coast, deep), "other", "deep_ocean", 0, 0, 20).id().equals("coast"), "world restriction");
        check(FishingZone.resolve(List.of(deep, coast), "aruvale", "deep_ocean", 51, 0, 20).id().equals("coast"), "x restriction");
        check(FishingZone.resolve(List.of(coast, deep), "aruvale", "deep_ocean", 0, -51, 20).id().equals("coast"), "z restriction");
        check(FishingZone.resolve(List.of(coast, deep), "aruvale", "deep_ocean", -50, 50, 18).id().equals("deep"), "inclusive coordinate/depth edges");
        check(FishingZone.resolve(List.of(coast, deep), "aruvale", "river", 0, 0, 20).id().equals(FishingZone.FALLBACK_ID), "general fallback");
        check(FishingZone.resolve(List.of(coast, deep), "aruvale", "deep_ocean", 0, 0, 0).id().equals(FishingZone.FALLBACK_ID), "dry water column");
        check(FishingZone.resolve(List.of(deep, tie), "aruvale", "deep_ocean", 0, 0, 20).id().equals("aaa"), "deterministic priority tie");
        check(FishingZone.matchesBiome("river", "minecraft:river"), "legacy biome id");
        check(FishingZone.matchesBiome("MINECRAFT:RIVER", "river"), "case-insensitive vanilla key");
        check(!FishingZone.matchesBiome("river", "custom:river"), "custom biome does not leak");
        check(FishingZone.matchesBiome("custom:river", "custom:river"), "custom biome exact");
        check(FishingZone.matchesBiome("*", "custom:river"), "biome wildcard");
        check(FishingZone.allows(List.of(), "deep"), "old fish always eligible by zone");
        check(FishingZone.allows(List.of("*"), null), "explicit wildcard");
        check(FishingZone.allows(List.of("deep"), "DEEP"), "required zone match");
        check(!FishingZone.allows(List.of("deep"), "coast"), "exclusive fish blocked");
        check(!FishingZone.allows(List.of("deep"), FishingZone.FALLBACK_ID), "fallback cannot leak exclusive fish");
        check(!FishingZone.allows(List.of("deep"), null), "missing zone cannot leak exclusive fish");
        check(!FishingZone.allows(List.of("__invalid_zone__"), "deep"), "malformed zone list blocked");
        try {
            zone("broken", 1, List.of("*"), List.of("*"), 20, 2, 0, 1, 0, 1);
            throw new AssertionError("invalid depth accepted");
        } catch (IllegalArgumentException expected) { checks++; }
        try {
            zone("broken", 1, List.of("*"), List.of("*"), 0, 10, 2, 1, 0, 1);
            throw new AssertionError("invalid coordinate range accepted");
        } catch (IllegalArgumentException expected) { checks++; }
        System.out.println("PASS " + checks + " habitat rule checks");
    }
}
