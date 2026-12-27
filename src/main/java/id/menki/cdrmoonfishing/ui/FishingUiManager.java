package id.menki.cdrmoonfishing.ui;

import id.menki.cdrmoonfishing.CdrMoonFishing;
import id.menki.cdrmoonfishing.contracts.ContractManager.ContractProgress;
import id.menki.cdrmoonfishing.leaderboard.GlobalLeaderboardManager;
import id.menki.cdrmoonfishing.leaderboard.LeaderboardMetric;
import id.menki.cdrmoonfishing.model.BaitDefinition;
import id.menki.cdrmoonfishing.model.FishDefinition;
import id.menki.cdrmoonfishing.model.FishRarity;
import id.menki.cdrmoonfishing.model.RodTierDefinition;
import id.menki.cdrmoonfishing.stats.PlayerStatsManager.FishDexEntry;
import id.menki.cdrmoonfishing.stats.PlayerStatsManager.StatsSnapshot;
import id.menki.cdrmoonfishing.tournament.TournamentManager;
import id.menki.cdrmoonfishing.tournament.TournamentManager.RankedEntry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class FishingUiManager {
    private static final int PAGE_SIZE = 28;
    private static final int[] CONTENT = {
        10,11,12,13,14,15,16, 19,20,21,22,23,24,25,
        28,29,30,31,32,33,34, 37,38,39,40,41,42,43
    };
    private static final int SLOT_PREV = 45;
    private static final int SLOT_INFO = 49;
    private static final int SLOT_HOME = 52;
    private static final int SLOT_ZONES = 47;
    private static final int SLOT_NEXT = 53;

    private static final int HUB_FISHDEX = 11;
    private static final int HUB_ROD = 13;
    private static final int HUB_CONTRACTS = 15;
    private static final int HUB_STATUS = 4;
    private static final int HUB_MARKET = 24;
    private static final int HUB_TOURNAMENT = 31;
    private static final int HUB_STATS = 33;
    private static final int HUB_REFRESH = 39;
    private static final int HUB_CLOSE = 41;

    private static final int HUB_BAIT = 20;
    private static final int HUB_SUPPLY = 22;
    private static final int HUB_MILESTONE = 29;
    private final CdrMoonFishing plugin;

    public FishingUiManager(CdrMoonFishing plugin) {
        this.plugin = plugin;
    }

    public void openHub(Player player) {
        boolean customIcons = plugin.gui().policy(player).icons();
        Inventory inventory = plugin.gui().create(player, new HubHolder(), 45, "Vephilim Fishing", "hub");

        StatsSnapshot stats = plugin.getPlayerStatsManager().snapshot(player);
        int totalFish = plugin.getFishRegistry().definitions().size();
        int discovered = activeDiscovered(player);
        double completion = totalFish == 0 ? 0.0 : discovered * 100.0 / totalFish;
        double collectionLuck = plugin.getMilestoneManager().collectionLuck(player);

        inventory.setItem(HUB_FISHDEX, icon(customIcons, "fishdex", Material.KNOWLEDGE_BOOK, "FishDex", NamedTextColor.GOLD,
                List.of(
                        Component.text("Koleksi " + discovered + "/" + totalFish, NamedTextColor.GRAY),
                        FishingTheme.progress(discovered, totalFish),
                        Component.text(String.format(Locale.US, "+%.0f%% Luck Koleksi", collectionLuck * 100.0), NamedTextColor.LIGHT_PURPLE),
                        Component.text("Klik untuk membuka FishDex", NamedTextColor.DARK_GRAY)
                )));

        ItemStack heldRod = player.getInventory().getItemInMainHand();
        RodTierDefinition tier = plugin.getRodManager().tier(heldRod);
        List<Component> rodLore = new ArrayList<>();
        if (tier == null) {
            rodLore.add(Component.text("Tidak memegang joran progres", NamedTextColor.GRAY));
            rodLore.add(Component.text("Lihat daftar tier dan perlengkapan", NamedTextColor.DARK_GRAY));
        } else {
            RodTierDefinition next = plugin.getRodRegistry().nextTier(tier);
            rodLore.add(Component.text("Tingkat: " + tier.displayName(), NamedTextColor.AQUA));
            rodLore.add(Component.text(next == null ? "Tier maksimum" : "Berikutnya: " + next.displayName(), FishingTheme.MUTED));
            rodLore.add(Component.text(String.format(Locale.US, "Kecepatan menyambar +%.0f%%", tier.biteSpeed()*100), FishingTheme.TIDE));
            rodLore.add(Component.text(String.format(Locale.US, "Luck +%.0f%% • Tarik %.2fx",
                    tier.rarityLuck() * 100.0, tier.reelMultiplier()), NamedTextColor.LIGHT_PURPLE));
        }
        rodLore.add(Component.text("Klik untuk detail joran", NamedTextColor.DARK_GRAY));
        inventory.setItem(HUB_ROD, icon(customIcons, "rod", Material.FISHING_ROD, "Joran Pancing", NamedTextColor.GOLD, rodLore));

        List<ContractProgress> contracts = plugin.getContractManager().progress(player);
        long completedContracts = contracts.stream().filter(ContractProgress::completed).count();
        List<Component> contractLore = new ArrayList<>();
        contractLore.add(Component.text("Hari ini: " + completedContracts + "/" + contracts.size() + " selesai",
                completedContracts == contracts.size() && !contracts.isEmpty() ? NamedTextColor.GREEN : NamedTextColor.GRAY));
        for (ContractProgress progress : contracts.stream().limit(2).toList()) {
            String marker = progress.completed() ? "✔ " : "• ";
            contractLore.add(Component.text(marker + progress.definition().displayName(),
                    progress.completed() ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
        }
        contractLore.add(Component.text("Klik untuk melihat kontrak", NamedTextColor.DARK_GRAY));
        inventory.setItem(HUB_CONTRACTS, icon(customIcons, "contracts", Material.WRITABLE_BOOK, "Kontrak Harian", NamedTextColor.GOLD, contractLore));

        BaitDefinition selectedBait = plugin.getBaitManager().selected(player);
        FishDefinition featured = plugin.getFishMarketManager().featuredFish();
        List<Component> statusLore = new ArrayList<>();
        statusLore.add(Component.text("Pemain: " + player.getName(), NamedTextColor.WHITE));
        statusLore.add(Component.text("XP nelayan: " + plugin.getPlayerStatsManager().fishingProgress(player.getUniqueId()).getLong("fisher.xp") + " • Klik untuk misi", FishingTheme.GOLD));
        statusLore.add(Component.text(String.format(Locale.US, "FishDex: %.1f%%", completion), NamedTextColor.AQUA));
        statusLore.add(Component.text("Umpan: " + (selectedBait == null ? "Tidak Ada" : selectedBait.displayName()),
                selectedBait == null ? NamedTextColor.GRAY : NamedTextColor.GOLD));
        statusLore.add(Component.text("Unggulan: " + (featured == null ? "Tidak Ada" : featured.displayName()),
                featured == null ? NamedTextColor.GRAY : NamedTextColor.LIGHT_PURPLE));
        inventory.setItem(HUB_STATUS, icon(customIcons, "profile", Material.NAUTILUS_SHELL, "Vephilim • Fishing", NamedTextColor.GOLD, statusLore));

        List<Component> marketLore = new ArrayList<>();
        if (featured != null) {
            double multiplier = Math.max(1.0, plugin.getConfig().getDouble("economy.market.featured-multiplier", 1.35));
            marketLore.add(Component.text("Unggulan: " + featured.displayName(), NamedTextColor.GOLD));
            marketLore.add(Component.text(String.format(Locale.US, "Bonus pasar x%.2f", multiplier), NamedTextColor.GREEN));
        } else {
            marketLore.add(Component.text("Tidak ada ikan unggulan hari ini", NamedTextColor.GRAY));
        }
        marketLore.add(Component.text("Klik untuk pergi ke pasar", NamedTextColor.DARK_GRAY));
        inventory.setItem(HUB_MARKET, icon(customIcons, "market", Material.EMERALD, "Pasar Ikan", NamedTextColor.GOLD, marketLore));

        TournamentManager tournament = plugin.getTournamentManager();
        List<Component> tournamentLore = new ArrayList<>();
        if (tournament.isActive()) {
            tournamentLore.add(Component.text("AKTIF • " + tournament.mode().displayName(), NamedTextColor.GREEN));
            tournamentLore.add(Component.text("Sisa waktu: " + formatDuration(tournament.remainingMillis() / 1000L), NamedTextColor.GRAY));
            tournamentLore.add(Component.text("Peserta: " + tournament.participantCount(), NamedTextColor.GRAY));
        } else tournamentLore.add(Component.text("Tidak ada turnamen aktif", NamedTextColor.GRAY));
        tournamentLore.add(Component.text("Klik untuk membuka turnamen", NamedTextColor.DARK_GRAY));
        inventory.setItem(HUB_TOURNAMENT, icon(customIcons, "tournament", Material.TOTEM_OF_UNDYING, "Turnamen", NamedTextColor.GOLD, tournamentLore));

        List<Component> statsLore = new ArrayList<>();
        statsLore.add(Component.text("Total tangkapan: " + stats.totalCatches(), NamedTextColor.GRAY));
        statsLore.add(Component.text(String.format(Locale.US, "Total berat: %.2f kg", stats.totalWeight()), NamedTextColor.GRAY));
        if (stats.biggestWeight() > 0.0) {
            statsLore.add(Component.text(String.format(Locale.US, "Terbesar: %.2f kg", stats.biggestWeight()), NamedTextColor.GREEN));
        }
        statsLore.add(Component.text("Klik untuk peringkat global", NamedTextColor.DARK_GRAY));
        inventory.setItem(HUB_STATS, icon(customIcons, "leaderboard", Material.COMPASS, "Statistik & Peringkat", NamedTextColor.GOLD, statsLore));

        inventory.setItem(HUB_BAIT, icon(customIcons, "bait", Material.GLOW_BERRIES, "Pilih Umpan", NamedTextColor.GOLD,
                List.of(Component.text(selectedBait == null ? "Belum memilih umpan" : selectedBait.displayName(), FishingTheme.MUTED),
                        Component.text("Klik untuk mengganti umpan", FishingTheme.TIDE))));
        inventory.setItem(HUB_SUPPLY, icon(customIcons, "supply", Material.ANVIL, "Perlengkapan", NamedTextColor.GOLD,
                List.of(Component.text("Joran, upgrade dan umpan", FishingTheme.MUTED),
                        Component.text("Kunjungi NPC perlengkapan di pasar", FishingTheme.TIDE))));
        inventory.setItem(HUB_MILESTONE, icon(customIcons, "milestones", Material.NETHER_STAR, "Pencapaian Koleksi", NamedTextColor.GOLD,
                List.of(Component.text(String.format(Locale.US, "Luck permanen +%.0f%%", collectionLuck*100), FishingTheme.TIDE))));
        inventory.setItem(HUB_REFRESH, button(Material.CLOCK, "Segarkan", NamedTextColor.AQUA,
                List.of(Component.text("Perbarui data menu", NamedTextColor.GRAY))));
        inventory.setItem(HUB_CLOSE, button(Material.BARRIER, "Tutup", NamedTextColor.RED,
                List.of(Component.text("Tutup menu memancing", NamedTextColor.GRAY))));

        player.openInventory(inventory);
    }

    public void openFishDex(Player player, int requestedPage) {
        boolean customIcons = plugin.gui().policy(player).icons();
        List<FishDefinition> fish = sortedFish();
        int maxPage = Math.max(1, (int) Math.ceil(fish.size() / (double) PAGE_SIZE));
        int page = clampPage(requestedPage, maxPage);
        Inventory inventory = plugin.gui().create(player, new FishDexHolder(page), 54, "FishDex • " + page + "/" + maxPage, "rows6");

        int start = (page - 1) * PAGE_SIZE;
        int end = Math.min(fish.size(), start + PAGE_SIZE);
        for (int index = start; index < end; index++) {
            FishDefinition definition = fish.get(index);
            FishDexEntry entry = plugin.getPlayerStatsManager().entry(player, definition.id());
            inventory.setItem(CONTENT[index - start], fishDexCard(definition, entry));
        }

        fillNavigation(inventory, page, maxPage);
        int discovered = activeDiscovered(player);
        double completion = fish.isEmpty() ? 0.0 : discovered * 100.0 / fish.size();
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Ditemukan: " + discovered + "/" + fish.size(), NamedTextColor.GRAY));
        lore.add(FishingTheme.progress(discovered, fish.size()));
        lore.add(Component.text(String.format(Locale.US, "Luck Koleksi: +%.0f%%",
                plugin.getMilestoneManager().collectionLuck(player) * 100.0), NamedTextColor.LIGHT_PURPLE));
        lore.add(Component.text("Klik untuk melihat progres milestone.", NamedTextColor.DARK_GRAY));
        inventory.setItem(SLOT_INFO, button(Material.KNOWLEDGE_BOOK, "Progres FishDex", NamedTextColor.AQUA, lore));
        inventory.setItem(SLOT_HOME, homeButton());
        inventory.setItem(SLOT_ZONES, icon(customIcons, "profile", Material.COMPASS, "Habitat Memancing", NamedTextColor.GOLD,
                List.of(Component.text("Jelajahi zona dan ikan eksklusif", FishingTheme.MUTED))));
        player.openInventory(inventory);
    }

    public void openLeaderboard(Player player, LeaderboardMetric metric, int requestedPage) {
        GlobalLeaderboardManager manager = plugin.getGlobalLeaderboardManager();
        List<GlobalLeaderboardManager.Entry> ranking = manager.ranking(metric);
        int maxPage = Math.max(1, (int) Math.ceil(ranking.size() / (double) PAGE_SIZE));
        int page = clampPage(requestedPage, maxPage);
        Inventory inventory = plugin.gui().create(player, new LeaderboardHolder(metric, page), 54, "Peringkat • " + metric.displayName(), "rows6");

        int start = (page - 1) * PAGE_SIZE;
        int end = Math.min(ranking.size(), start + PAGE_SIZE);
        for (int index = start; index < end; index++) {
            GlobalLeaderboardManager.Entry entry = ranking.get(index);
            int place = index + 1;
            Material material = place == 1 ? Material.GOLD_INGOT : place <= 3 ? Material.IRON_INGOT : Material.PAPER;
            NamedTextColor color = place == 1 ? NamedTextColor.GOLD : place <= 3 ? NamedTextColor.AQUA : NamedTextColor.GRAY;
            inventory.setItem(CONTENT[index - start], button(material, "#" + place + " " + entry.name(), color,
                    List.of(Component.text(manager.formatValue(metric, entry), NamedTextColor.WHITE))));
        }

        fillNavigation(inventory, page, maxPage);
        inventory.setItem(46, metricButton(LeaderboardMetric.CATCHES, metric));
        inventory.setItem(47, metricButton(LeaderboardMetric.WEIGHT, metric));
        inventory.setItem(48, metricButton(LeaderboardMetric.BIGGEST, metric));
        inventory.setItem(50, metricButton(LeaderboardMetric.LEGENDARY, metric));
        inventory.setItem(SLOT_INFO, button(Material.COMPASS, "Peringkat Sepanjang Masa", NamedTextColor.AQUA,
                List.of(Component.text("Klik kategori di bawah untuk mengganti peringkat.", NamedTextColor.GRAY))));
        inventory.setItem(SLOT_HOME, homeButton());
        player.openInventory(inventory);
    }

    public void openTournament(Player player, int requestedPage) {
        TournamentManager manager = plugin.getTournamentManager();
        List<RankedEntry> ranking = manager.isActive() ? manager.ranking() : List.of();
        int maxPage = Math.max(1, (int) Math.ceil(ranking.size() / (double) PAGE_SIZE));
        int page = clampPage(requestedPage, maxPage);
        Inventory inventory = plugin.gui().create(player, new TournamentHolder(page), 54, "Turnamen Memancing", "rows6");

        if (!manager.isActive()) {
            inventory.setItem(22, button(Material.CLOCK, "Tidak Ada Turnamen Aktif", NamedTextColor.GRAY,
                    List.of(Component.text("Admin dapat memulai dengan /fishtournament start.", NamedTextColor.DARK_GRAY))));
        } else {
            int start = (page - 1) * PAGE_SIZE;
            int end = Math.min(ranking.size(), start + PAGE_SIZE);
            for (int index = start; index < end; index++) {
                RankedEntry entry = ranking.get(index);
                Material material = entry.place() == 1 ? Material.DIAMOND : entry.place() <= 3 ? Material.EMERALD : Material.PAPER;
                NamedTextColor color = entry.place() == 1 ? NamedTextColor.GOLD
                        : entry.place() <= 3 ? NamedTextColor.AQUA : NamedTextColor.GRAY;
                inventory.setItem(CONTENT[index - start], button(material, "#" + entry.place() + " " + entry.name(), color,
                        List.of(
                                Component.text("Skor: " + manager.formatScore(entry.score()), NamedTextColor.WHITE),
                                Component.text("Tangkapan: " + entry.catches(), NamedTextColor.GRAY)
                        )));
            }
        }

        fillNavigation(inventory, page, maxPage);
        List<Component> info = new ArrayList<>();
        info.add(Component.text("Status: " + (manager.isActive() ? "AKTIF" : "TIDAK AKTIF"),
                manager.isActive() ? NamedTextColor.GREEN : NamedTextColor.GRAY));
        if (manager.isActive()) {
            info.add(Component.text("Mode: " + manager.mode().displayName(), NamedTextColor.GRAY));
            info.add(Component.text("Sisa waktu: " + formatDuration(manager.remainingMillis() / 1000L), NamedTextColor.GRAY));
            info.add(Component.text("Peserta: " + manager.participantCount(), NamedTextColor.GRAY));
        }
        inventory.setItem(SLOT_INFO, button(Material.CLOCK, "Status Turnamen", NamedTextColor.AQUA, info));
        inventory.setItem(SLOT_HOME, homeButton());
        player.openInventory(inventory);
    }

    public boolean isManaged(Inventory inventory) {
        return inventory != null && (inventory.getHolder() instanceof HubHolder
                || inventory.getHolder() instanceof FishDexHolder
                || inventory.getHolder() instanceof LeaderboardHolder
                || inventory.getHolder() instanceof TournamentHolder
                || inventory.getHolder() instanceof DetailHolder);
    }

    public void handleClick(Player player, Inventory inventory, int rawSlot) {
        if (inventory.getHolder() instanceof DetailHolder holder) { detailClick(player, holder, rawSlot); return; }
        if (inventory.getHolder() instanceof HubHolder) {
            switch (rawSlot) {
                case HUB_STATUS -> player.performCommand("cdrmoonfishing:fishquests");
                case HUB_FISHDEX -> openFishDex(player, 1);
                case HUB_ROD -> openDetail(player, Detail.RODS, 1);
                case HUB_CONTRACTS -> openDetail(player, Detail.CONTRACTS, 1);
                case HUB_BAIT -> openDetail(player, Detail.BAIT, 1);
                case HUB_MILESTONE -> openDetail(player, Detail.MILESTONES, 1);
                case HUB_SUPPLY, HUB_MARKET -> plugin.getMarketAccessManager().teleportToMarket(player);
                case HUB_TOURNAMENT -> openTournament(player, 1);
                case HUB_STATS -> openLeaderboard(player, LeaderboardMetric.CATCHES, 1);
                case HUB_REFRESH -> openHub(player);
                case HUB_CLOSE -> player.closeInventory();
                default -> { }
            }
            return;
        }

        if (inventory.getHolder() instanceof FishDexHolder holder) {
            if (rawSlot == SLOT_PREV) openFishDex(player, holder.page() - 1);
            else if (rawSlot == SLOT_NEXT) openFishDex(player, holder.page() + 1);
            else if (rawSlot == SLOT_HOME) openHub(player);
            else if (rawSlot == SLOT_ZONES) openZones(player);
            else if (rawSlot == SLOT_INFO) {
                openDetail(player, Detail.MILESTONES, 1);
            }
            return;
        }

        if (inventory.getHolder() instanceof LeaderboardHolder holder) {
            if (rawSlot == SLOT_PREV) openLeaderboard(player, holder.metric(), holder.page() - 1);
            else if (rawSlot == SLOT_NEXT) openLeaderboard(player, holder.metric(), holder.page() + 1);
            else if (rawSlot == SLOT_HOME) openHub(player);
            else if (rawSlot == 46) openLeaderboard(player, LeaderboardMetric.CATCHES, 1);
            else if (rawSlot == 47) openLeaderboard(player, LeaderboardMetric.WEIGHT, 1);
            else if (rawSlot == 48) openLeaderboard(player, LeaderboardMetric.BIGGEST, 1);
            else if (rawSlot == 50) openLeaderboard(player, LeaderboardMetric.LEGENDARY, 1);
            return;
        }

        if (inventory.getHolder() instanceof TournamentHolder holder) {
            if (rawSlot == SLOT_PREV) openTournament(player, holder.page() - 1);
            else if (rawSlot == SLOT_NEXT) openTournament(player, holder.page() + 1);
            else if (rawSlot == SLOT_HOME) openHub(player);
        }
    }

    enum Detail { RODS, CONTRACTS, BAIT, MILESTONES, ZONES }

    public void openZones(Player player) { openDetail(player, Detail.ZONES, 1); }


    private void openDetail(Player player, Detail detail, int requestedPage) {
        List<ItemStack> cards = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        String name = switch (detail) {
            case RODS -> "Joran & Tier";
            case CONTRACTS -> "Kontrak Harian";
            case BAIT -> "Pilih Umpan";
            case MILESTONES -> "Pencapaian FishDex";
            case ZONES -> "Habitat Memancing";
        };
        switch (detail) {
            case RODS -> {
                for (RodTierDefinition tier : plugin.getRodRegistry().tiers()) {
                    cards.add(button(Material.FISHING_ROD, tier.displayName(), NamedTextColor.GOLD, List.of(
                            Component.text(String.format(Locale.US, "Tarikan %.2fx", tier.reelMultiplier()), FishingTheme.TIDE),
                            Component.text(String.format(Locale.US, "Luck +%.0f%%", tier.rarityLuck()*100), FishingTheme.MUTED),
                            Component.text(String.format(Locale.US, "Kecepatan +%.0f%%", tier.biteSpeed()*100), FishingTheme.MUTED),
                            Component.text("Upgrade melalui NPC perlengkapan", FishingTheme.MUTED))));
                }
            }
            case CONTRACTS -> {
                for (ContractProgress progress : plugin.getContractManager().progress(player)) {
                    var def = progress.definition();
                    cards.add(button(progress.completed() ? Material.ENCHANTED_BOOK : Material.WRITABLE_BOOK,
                            def.displayName(), progress.completed() ? NamedTextColor.GREEN : NamedTextColor.GOLD, List.of(
                                    Component.text(def.description(), FishingTheme.IVORY),
                                    FishingTheme.progress(progress.progress(), def.target()),
                                    Component.text(plugin.getContractManager().rewardSummary(def), FishingTheme.GOLD),
                                    Component.text(progress.completed() ? "Selesai" : "Hadiah otomatis saat selesai", FishingTheme.MUTED))));
                }
            }
            case BAIT -> {
                for (BaitDefinition bait : plugin.getBaitRegistry().definitions().values()) {
                    int count = plugin.getBaitRegistry().count(player, bait);
                    boolean selected = bait.id().equals(plugin.getBaitManager().selectedId(player));
                    cards.add(button(bait.material(), bait.displayName(), selected ? NamedTextColor.GREEN : NamedTextColor.GOLD,
                            List.of(Component.text("Tersedia: " + count, FishingTheme.IVORY),
                                    Component.text(selected ? "Sedang dipakai" : count > 0 ? "Klik untuk memilih" : "Tidak tersedia",
                                            count > 0 ? FishingTheme.TIDE : FishingTheme.MUTED))));
                    ids.add(bait.id());
                }
            }
            case MILESTONES -> {
                plugin.getMilestoneManager().evaluate(player, false);
                for (var milestone : plugin.getMilestoneManager().definitions()) {
                    boolean claimed = plugin.getMilestoneManager().isClaimed(player, milestone.id());
                    cards.add(button(claimed ? Material.NETHER_STAR : Material.BOOK,
                            milestone.displayName(), claimed ? NamedTextColor.GREEN : NamedTextColor.GOLD,
                            List.of(Component.text(plugin.getMilestoneManager().requirement(player, milestone), FishingTheme.IVORY),
                                    Component.text(String.format(Locale.US, "Luck permanen +%.0f%%", milestone.luckBonus()*100), FishingTheme.TIDE),
                                    Component.text(claimed ? "Hadiah diterima" : "Belum tercapai", FishingTheme.MUTED))));
                }
            }
            case ZONES -> {
                for (var zone : plugin.getZoneRegistry().zones()) {
                    var species = plugin.getFishRegistry().definitions().values().stream()
                            .filter(fish -> plugin.getFishRegistry().exclusiveTo(fish.id(), zone.id())).toList();
                    int discovered = (int) species.stream().filter(fish -> plugin.getPlayerStatsManager()
                            .entry(player, fish.id()).discovered()).count();
                    List<Component> lore = new ArrayList<>();
                    if (!zone.description().isBlank()) lore.add(Component.text(zone.description(), FishingTheme.IVORY));
                    lore.add(Component.text("Kedalaman: " + zone.minDepth() + "–" + zone.maxDepth() + " blok", FishingTheme.MUTED));
                    lore.add(Component.text("Dunia: " + (zone.worlds().isEmpty() || zone.worlds().contains("*")
                            ? "Semua" : String.join(", ", zone.worlds())), FishingTheme.MUTED));
                    if (zone.biomes().isEmpty() || zone.biomes().contains("*")) {
                        lore.add(Component.text("Biome: bebas", FishingTheme.MUTED));
                    } else {
                        for (String biome : zone.biomes()) lore.add(Component.text("• " + biome.replace("minecraft:", ""), FishingTheme.MUTED));
                    }
                    if (zone.bounded()) {
                        lore.add(Component.text("X: " + bounds(zone.minX(), zone.maxX()), FishingTheme.MUTED));
                        lore.add(Component.text("Z: " + bounds(zone.minZ(), zone.maxZ()), FishingTheme.MUTED));
                    }
                    lore.add(Component.text("Koleksi eksklusif: " + discovered + "/" + species.size(), FishingTheme.GOLD));
                    if (!species.isEmpty()) lore.add(FishingTheme.progress(discovered, species.size()));
                    if (species.isEmpty()) lore.add(Component.text("Ikan umum tetap dapat ditemukan", FishingTheme.MUTED));
                    cards.add(button(zoneMaterial(zone.id()), zone.displayName(), NamedTextColor.GOLD, lore));
                }
            }
        }
        int maxPage = Math.max(1, (cards.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = clampPage(requestedPage, maxPage);
        int start = (page - 1) * PAGE_SIZE;
        int end = Math.min(cards.size(), start + PAGE_SIZE);
        List<String> visibleIds = detail == Detail.BAIT ? List.copyOf(ids.subList(start,end)) : List.of();
        Inventory inventory = plugin.gui().create(player, new DetailHolder(detail, page, visibleIds), 54, name, "rows6");
        for (int index = start; index < end; index++) inventory.setItem(CONTENT[index-start], cards.get(index));
        fillNavigation(inventory, page, maxPage);
        inventory.setItem(SLOT_HOME, homeButton());
        if (detail == Detail.BAIT) {
            inventory.setItem(SLOT_INFO, button(Material.BARRIER, "Tanpa Umpan", NamedTextColor.GOLD,
                    List.of(Component.text("Nonaktifkan pilihan umpan", FishingTheme.MUTED))));
        } else if (detail == Detail.ZONES) {
            inventory.setItem(SLOT_INFO, FishingTheme.back("Kembali ke FishDex"));
        } else if (detail == Detail.MILESTONES) {
            inventory.setItem(SLOT_INFO, button(Material.COMPASS, "FishDex", NamedTextColor.GOLD,
                    List.of(Component.text("Kembali ke koleksi ikan", FishingTheme.MUTED))));
        } else if (detail == Detail.RODS) {
            inventory.setItem(SLOT_INFO, button(Material.ANVIL, "Kunjungi Perlengkapan", NamedTextColor.GOLD,
                    List.of(Component.text("Pergi ke pasar dan cari NPC perlengkapan", FishingTheme.MUTED))));
        }
        player.openInventory(inventory);
    }

    private void detailClick(Player player, DetailHolder holder, int slot) {
        if (slot == SLOT_HOME) { openHub(player); return; }
        if (slot == SLOT_PREV || slot == SLOT_NEXT) {
            openDetail(player, holder.detail(), holder.page() + (slot == SLOT_PREV ? -1 : 1));
            return;
        }
        if (slot == SLOT_INFO) {
            switch (holder.detail()) {
                case BAIT -> { plugin.getBaitManager().clearSelection(player); openDetail(player, Detail.BAIT, holder.page()); }
                case MILESTONES, ZONES -> openFishDex(player, 1);
                case RODS -> plugin.getMarketAccessManager().teleportToMarket(player);
                default -> { }
            }
            return;
        }
        if (holder.detail() != Detail.BAIT) return;
        for (int i = 0; i < holder.ids().size(); i++) {
            if (CONTENT[i] != slot) continue;
            if (!plugin.getBaitManager().select(player, holder.ids().get(i))) {
                player.sendMessage(Component.text("Umpan tidak tersedia di inventory.", NamedTextColor.RED));
            }
            openDetail(player, Detail.BAIT, holder.page());
            break;
        }
    }

    private record DetailHolder(Detail detail, int page, List<String> ids) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private String bounds(int min, int max) {
        return (min == Integer.MIN_VALUE ? "bebas" : String.valueOf(min)) + " — "
                + (max == Integer.MAX_VALUE ? "bebas" : String.valueOf(max));
    }

    private Material zoneMaterial(String id) {
        return switch (id) {
            case "river" -> Material.WATER_BUCKET;
            case "coast" -> Material.NAUTILUS_SHELL;
            case "swamp" -> Material.LILY_PAD;
            case "frozen" -> Material.PACKED_ICE;
            case "cavern" -> Material.AMETHYST_SHARD;
            case "deep_sea" -> Material.PRISMARINE_SHARD;
            default -> Material.COMPASS;
        };
    }

    private ItemStack fishDexCard(FishDefinition fish, FishDexEntry entry) {
        List<Component> lore = new ArrayList<>();
        List<String> zones = plugin.getFishRegistry().requiredZones(fish.id());
        if (zones.isEmpty() || zones.contains("*")) lore.add(Component.text("Habitat: perairan umum", FishingTheme.MUTED));
        else for (String id : zones) {
            var zone = plugin.getZoneRegistry().get(id);
            lore.add(Component.text("Habitat: " + (zone == null ? id + " (nonaktif)" : zone.displayName()), FishingTheme.GOLD));
        }
        lore.add(Component.text("Kedalaman: " + fish.minDepth() + "–" + fish.maxDepth() + " blok", FishingTheme.MUTED));
        if (!fish.requiredBaits().isEmpty()) {
            lore.add(Component.text("Umpan wajib: " + String.join(", ", fish.requiredBaits()), FishingTheme.MUTED));
        }
        if (!fish.weather().isEmpty() && !fish.weather().contains("ANY"))
            lore.add(Component.text("Cuaca: " + String.join(", ", fish.weather()), FishingTheme.MUTED));
        if (!fish.time().isEmpty() && !fish.time().contains("ANY"))
            lore.add(Component.text("Waktu: " + String.join(", ", fish.time()), FishingTheme.MUTED));

        if (!entry.discovered()) {
            lore.add(Component.text("Tangkap spesies ini untuk membukanya.", FishingTheme.MUTED));
            return button(Material.GRAY_STAINED_GLASS_PANE, "???", NamedTextColor.DARK_GRAY, lore);
        }
        lore.add(Component.text("Kelangkaan: " + fish.rarity().displayName(), rarityColor(fish.rarity())));
        lore.add(Component.text("Ditangkap: " + entry.count(), FishingTheme.MUTED));
        lore.add(Component.text(String.format(Locale.US, "Terbaik: %.2f kg", entry.bestWeight()), FishingTheme.TIDE));
        return FishingTheme.style(plugin.getFishItemProviderManager().createBaseItem(fish).item(), fish.displayName(), rarityColor(fish.rarity()), lore);
    }

    private ItemStack metricButton(LeaderboardMetric metric, LeaderboardMetric selected) {
        boolean active = metric == selected;
        Material material = active ? Material.LIME_DYE : Material.GRAY_DYE;
        return button(material, metric.displayName(), active ? NamedTextColor.GREEN : NamedTextColor.GRAY,
                List.of(Component.text(active ? "Dipilih" : "Klik untuk melihat", NamedTextColor.DARK_GRAY)));
    }

    private void fillNavigation(Inventory inventory, int page, int maxPage) {
        if (page > 1) inventory.setItem(SLOT_PREV, button(Material.ARROW, "Halaman Sebelumnya", NamedTextColor.AQUA,
                List.of(Component.text("Halaman " + Math.max(1, page - 1), NamedTextColor.GRAY))));
        if (page < maxPage) inventory.setItem(SLOT_NEXT, button(Material.ARROW, "Halaman Berikutnya", NamedTextColor.AQUA,
                List.of(Component.text("Halaman " + Math.min(maxPage, page + 1), NamedTextColor.GRAY))));
    }

    private ItemStack homeButton() {
        return FishingTheme.back("Menu utama Vephilim Fishing");
    }

    private ItemStack button(Material material, String name, NamedTextColor color, List<Component> lore) {
        return FishingTheme.button(material, name, color == NamedTextColor.AQUA ? FishingTheme.TIDE : color, lore);
    }

    private ItemStack icon(boolean customIcons, String key, Material material, String name, NamedTextColor color, List<Component> lore) {
        if (!customIcons) return button(material, name, color, lore);
        return FishingTheme.icon(plugin, key, material, name,
                color == NamedTextColor.AQUA ? FishingTheme.TIDE : color == NamedTextColor.GOLD ? FishingTheme.GOLD : color, lore);
    }

    private List<FishDefinition> sortedFish() {
        List<FishDefinition> fish = new ArrayList<>(plugin.getFishRegistry().definitions().values());
        fish.sort(Comparator.comparingInt((FishDefinition value) -> value.rarity().ordinal())
                .thenComparing(FishDefinition::displayName, String.CASE_INSENSITIVE_ORDER));
        return fish;
    }

    private int activeDiscovered(Player player) {
        int count = 0;
        for (FishDefinition fish : plugin.getFishRegistry().definitions().values()) {
            if (plugin.getPlayerStatsManager().entry(player, fish.id()).discovered()) count++;
        }
        return count;
    }

    private NamedTextColor rarityColor(FishRarity rarity) {
        return switch (rarity) {
            case COMMON -> NamedTextColor.WHITE;
            case UNCOMMON -> NamedTextColor.GREEN;
            case RARE -> NamedTextColor.AQUA;
            case EPIC -> NamedTextColor.LIGHT_PURPLE;
            case LEGENDARY -> NamedTextColor.GOLD;
        };
    }

    private int clampPage(int requestedPage, int maxPage) {
        return Math.max(1, Math.min(Math.max(1, requestedPage), maxPage));
    }

    private String formatDuration(long seconds) {
        long minutes = Math.max(0, seconds) / 60L;
        long remain = Math.max(0, seconds) % 60L;
        return String.format(Locale.US, "%02d:%02d", minutes, remain);
    }

    public record HubHolder() implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public record FishDexHolder(int page) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public record LeaderboardHolder(LeaderboardMetric metric, int page) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public record TournamentHolder(int page) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
}
