package id.menki.cdrmoonfishing.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.List;

/** The same quiet, antique-gold theme for every fishing inventory. */
public final class FishingTheme {
    public static final TextColor GOLD = TextColor.color(0xC8AE7B);
    public static final TextColor IVORY = TextColor.color(0xE8E2D6);
    public static final TextColor MUTED = TextColor.color(0xA1A7A7);
    public static final TextColor TIDE = TextColor.color(0x9CAEB3);
    private FishingTheme() {}

    public static Component title(String name) {
        return Component.text("☾ ", GOLD).append(Component.text(name, IVORY));
    }

    public static ItemStack button(Material material, String name, TextColor color, List<Component> lore) {
        return style(new ItemStack(material), name, color, lore);
    }

    public static ItemStack style(ItemStack item, String name, TextColor color, List<Component> lore) {
        item = item.clone();
        item.setAmount(1);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color).decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(lore.stream().map(line -> line.decoration(TextDecoration.ITALIC, false)).toList());
        item.setItemMeta(meta);
        return item;
    }

    /** Optional ItemsAdder asset IDs; an absent pack or invalid ID never disables the menu. */
    public static ItemStack icon(JavaPlugin plugin, String key, Material fallback, String name,
                                 TextColor color, List<Component> lore) {
        String id = plugin.getConfig().getString("ui.icons." + key, "");
        if (id != null && !id.isBlank() && plugin.getServer().getPluginManager().isPluginEnabled("ItemsAdder")) {
            try {
                Class<?> api = Class.forName("dev.lone.itemsadder.api.CustomStack");
                Object instance = api.getMethod("getInstance", String.class).invoke(null, id);
                if (instance != null && api.getMethod("getItemStack").invoke(instance) instanceof ItemStack item
                        && !item.getType().isAir()) {
                    return style(item, name, color, lore);
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
                // Optional cosmetic provider; vanilla fallback remains available.
            }
        }
        return button(fallback, name, color, lore);
    }

    private static ItemStack pane(Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.empty());
        item.setItemMeta(meta);
        return item;
    }

    public static void frame(Inventory inv) {
        int last = inv.getSize() - 9;
        for (int slot = 0; slot < inv.getSize(); slot++) {
            int col = slot % 9;
            if (slot < 9 || slot >= last) {
                inv.setItem(slot, pane(col == 0 || col == 8 ? Material.BROWN_STAINED_GLASS_PANE
                        : Material.BLACK_STAINED_GLASS_PANE));
            } else if (col == 0 || col == 8) {
                inv.setItem(slot, pane(Material.GRAY_STAINED_GLASS_PANE));
            }
        }
    }

    public static ItemStack back(String destination) {
        return button(Material.ARROW, "Kembali", GOLD,
                List.of(Component.text(destination, MUTED)));
    }

    public static Component progress(double value, double total) {
        double ratio = total <= 0 ? 0 : Math.max(0, Math.min(1, value / total));
        int filled = (int) Math.floor(ratio * 10);
        return Component.text("▰".repeat(filled), TIDE)
                .append(Component.text("▱".repeat(10 - filled), NamedTextColor.DARK_GRAY))
                .append(Component.text(String.format(java.util.Locale.US, " %.0f%%", ratio * 100), IVORY));
    }
}
