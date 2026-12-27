package id.menki.cdrmoonfishing.ui;

import id.menki.cdrmoonfishing.CdrMoonFishing;
import id.menki.cdrmoonfishing.supply.SupplyShopManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class GuiPresentation implements Listener {
    private final CdrMoonFishing plugin;
    private final NamespacedKey vanilla;
    private final Map<UUID, Pack> packs = new HashMap<>();
    private record Pack(UUID id, String status) {}

    public GuiPresentation(CdrMoonFishing plugin) {
        this.plugin = plugin;
        vanilla = new NamespacedKey(plugin, "vanilla_gui");
    }

    public void preferVanilla(Player player, boolean value) {
        var data = player.getPersistentDataContainer();
        if (value) data.set(vanilla, PersistentDataType.BYTE, (byte) 1);
        else data.remove(vanilla);
    }

    private String packId() { return plugin.getConfig().getString("gui.pack-id", "").trim(); }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        packs.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void packStatus(PlayerResourcePackStatusEvent event) {
        if (!GuiPolicy.accepts(packId(), event.getID())) return;
        Player player = event.getPlayer();
        Pack previous = packs.put(player.getUniqueId(), new Pack(event.getID(), event.getStatus().name()));
        if (!Bukkit.getPluginManager().isPluginEnabled("ItemsAdder")) return;
        if (previous != null && !"SUCCESSFULLY_LOADED".equals(previous.status())) return;
        if (previous == null && !"CUSTOM".equalsIgnoreCase(mode())) return;
        if (event.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) return;
        Inventory top = player.getOpenInventory().getTopInventory();
        if (!plugin.getFishingUiManager().isManaged(top) && !plugin.getFishMarketManager().isMarket(top)
                && !(top.getHolder() instanceof FishingAdmin.Menu) && !(top.getHolder() instanceof SupplyShopManager.SupplyHolder)) return;
        // Do not reopen shops programmatically: keep the NPC access check intact.
        if (!"VANILLA".equalsIgnoreCase(mode()) && !forced(player)) {
            player.closeInventory();
            player.sendMessage(Component.text("Resource pack berubah. Buka ulang menu memancing.", FishingTheme.IVORY));
        }
    }

    public String mode() { return plugin.getConfig().getString("gui.mode", "AUTO"); }

    private boolean forced(Player player) {
        return player.getPersistentDataContainer().has(vanilla, PersistentDataType.BYTE);
    }

    private boolean bedrock(UUID uuid) {
        String[][] bridges = {
                {"floodgate", "org.geysermc.floodgate.api.FloodgateApi", "getInstance", "isFloodgatePlayer"},
                {"Geyser-Spigot", "org.geysermc.geyser.api.GeyserApi", "api", "isBedrockPlayer"}
        };
        for (String[] bridge : bridges) {
            var provider = Bukkit.getPluginManager().getPlugin(bridge[0]);
            if (provider == null || !provider.isEnabled()) continue;
            try {
                Class<?> api = Class.forName(bridge[1], true, provider.getClass().getClassLoader());
                Object instance = api.getMethod(bridge[2]).invoke(null);
                if (Boolean.TRUE.equals(api.getMethod(bridge[3], UUID.class).invoke(instance, uuid))) return true;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // A missing bridge cannot substitute for a positive pack status.
            }
        }
        return false;
    }

    public GuiPolicy policy(Player player) {
        var config = plugin.getConfig();
        if (!Bukkit.getPluginManager().isPluginEnabled("ItemsAdder") || forced(player)) return GuiPolicy.VANILLA;
        String id = packId();
        Pack pack = packs.get(player.getUniqueId());
        String status = null;
        if (pack != null && GuiPolicy.accepts(id, pack.id())) status = pack.status();
        else if (id.isEmpty() && player.getResourcePackStatus() != null) status = player.getResourcePackStatus().name();
        return GuiPolicy.choose(mode(), true, bedrock(player.getUniqueId()), status, !id.isEmpty(),
                config.getBoolean("gui.vanilla-fallback", true), config.getBoolean("gui.custom-background", true),
                config.getBoolean("gui.custom-icons", true));
    }

    public Inventory create(Player player, InventoryHolder holder, int slots, String title, String layout) {
        if (policy(player).background()) {
            String id = plugin.getConfig().getString("gui.backgrounds." + layout, "");
            Component custom = texturedTitle(id, title);
            if (custom != null) return Bukkit.createInventory(holder, slots, custom);
        }
        Inventory inventory = Bukkit.createInventory(holder, slots, FishingTheme.title(title));
        FishingTheme.frame(inventory);
        return inventory;
    }

    static Component texturedTitle(String id, String title) {
        if (id == null || id.isBlank()) return null;
        try {
            return texturedTitle(Class.forName("dev.lone.itemsadder.api.FontImages.FontImageWrapper"), id, title);
        } catch (ClassNotFoundException | LinkageError | RuntimeException missing) {
            return null;
        }
    }

    static Component texturedTitle(Class<?> api, String id, String title) {
        try {
            Object wrapper = api.getConstructor(String.class).newInstance(id);
            if (!Boolean.TRUE.equals(api.getMethod("exists").invoke(wrapper))) return null;
            String glyph = (String) api.getMethod("getString").invoke(wrapper);
            if (glyph == null || glyph.isBlank()) return null;
            var offset = api.getMethod("applyPixelsOffsetToString", String.class, int.class);
            // Chest text starts at x=8. The opaque 176px bitmap advances 177px.
            String left = ((String) offset.invoke(null, "X", -8)).replace("X", "");
            String reset = ((String) offset.invoke(null, "X", -169)).replace("X", "");
            if (left.isEmpty() || reset.isEmpty()) return null;
            return Component.text(left + glyph + reset, NamedTextColor.WHITE).append(FishingTheme.title(title));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException missing) {
            return null;
        }
    }

    public String describe(Player player) {
        GuiPolicy policy = policy(player);
        boolean hub = policy.background() && texturedTitle(plugin.getConfig().getString("gui.backgrounds.hub"), "") != null;
        return "GUI " + mode() + " • latar utama " + (hub ? "custom" : "vanilla")
                + " • ikon " + (policy.icons() ? "sesuai ketersediaan" : "vanilla");
    }
}
