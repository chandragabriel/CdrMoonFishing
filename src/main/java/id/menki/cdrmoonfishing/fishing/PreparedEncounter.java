package id.menki.cdrmoonfishing.fishing;

import id.menki.cdrmoonfishing.model.FishDefinition;

public record PreparedEncounter(
        FishDefinition fish,
        String region,
        int depth,
        String weather,
        String time,
        String baitId,
        String zoneId,
        String worldName
) {
    public PreparedEncounter(FishDefinition fish, String region, int depth, String weather, String time, String baitId) {
        this(fish, region, depth, weather, time, baitId, "wild_waters", "");
    }
}
