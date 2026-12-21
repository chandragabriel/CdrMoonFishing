package id.menki.cdrmoonfishing.api;

import id.menki.cdrmoonfishing.model.FishRarity;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;
import java.util.UUID;

/** Synchronous post-catch notification for optional profession/quest integrations.
 * Fired once, after the item is delivered and fishing progress has been recorded.
 * Non-cancellable: listeners must not issue a second base fishing reward.
 */
public final class FishingCatchEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID catchId;
    private final String fishId;
    private final FishRarity rarity;
    private final double weightKg;
    private final String biome;
    private final int depth;
    private final String zoneId;
    private final String worldName;
    private final ItemStack item;

    public FishingCatchEvent(Player player, UUID catchId, String fishId, FishRarity rarity,
                             double weightKg, String biome, int depth, ItemStack item) {
        this(player, catchId, fishId, rarity, weightKg, biome, depth, item, "wild_waters", "");
    }

    public FishingCatchEvent(Player player, UUID catchId, String fishId, FishRarity rarity,
                             double weightKg, String biome, int depth, ItemStack item, String zoneId, String worldName) {
        super(player);
        this.catchId = catchId;
        this.fishId = fishId;
        this.rarity = rarity;
        this.weightKg = weightKg;
        this.biome = biome;
        this.depth = depth;
        this.zoneId = zoneId;
        this.worldName = worldName;
        this.item = item.clone();
    }

    public UUID getCatchId() { return catchId; }
    public String getFishId() { return fishId; }
    public FishRarity getRarity() { return rarity; }
    public double getWeightKg() { return weightKg; }
    public String getBiome() { return biome; }
    public int getDepth() { return depth; }
    public String getZoneId() { return zoneId; }
    public String getWorldName() { return worldName; }
    public ItemStack getItem() { return item.clone(); }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
