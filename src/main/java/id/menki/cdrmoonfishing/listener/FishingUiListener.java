package id.menki.cdrmoonfishing.listener;

import id.menki.cdrmoonfishing.CdrMoonFishing;
import id.menki.cdrmoonfishing.ui.FishingUiManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class FishingUiListener implements Listener {
    private final FishingUiManager ui;
    private final CdrMoonFishing plugin;

    public FishingUiListener(FishingUiManager ui) {
        this.ui = ui;
        this.plugin = (CdrMoonFishing) JavaPlugin.getProvidingPlugin(FishingUiListener.class);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!ui.isManaged(event.getView().getTopInventory())) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) return;

        if (!event.isLeftClick() && !event.isRightClick()) return;
        var top = event.getView().getTopInventory();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory().equals(top)) {
                ui.handleClick(player, top, rawSlot);
            }
        });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (ui.isManaged(event.getView().getTopInventory())) event.setCancelled(true);
    }
}
