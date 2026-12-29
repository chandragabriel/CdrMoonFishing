package id.menki.cdrmoonfishing.tournament;

import id.menki.cdrmoonfishing.CdrMoonFishing;
import id.menki.cdrmoonfishing.economy.VaultEconomyHook;
import id.menki.cdrmoonfishing.economy.RewardTransfer;
import id.menki.cdrmoonfishing.storage.AtomicYaml;
import id.menki.cdrmoonfishing.model.FishDefinition;
import id.menki.cdrmoonfishing.model.FishRarity;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class TournamentManager {
    private final CdrMoonFishing plugin;
    private final VaultEconomyHook economy;
    private final File stateFile;
    private final File historyFile;
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();
    private final YamlConfiguration state;

    private boolean active;
    private TournamentMode mode = TournamentMode.POINTS;
    private long startedAt;
    private long endsAt;
    private BukkitTask ticker;
    private long lastPendingRetry;

    public TournamentManager(CdrMoonFishing plugin, VaultEconomyHook economy) {
        this.plugin = plugin;
        this.economy = economy;
        this.stateFile = new File(plugin.getDataFolder(), "tournament.yml");
        this.historyFile = new File(plugin.getDataFolder(), "tournament-history.yml");
        state = AtomicYaml.read(stateFile);
        if (stateFile.exists() && !state.isBoolean("active")) throw new IllegalStateException("Invalid tournament.yml");
        if (state.getConfigurationSection("review-payments") != null &&
                !state.getConfigurationSection("review-payments").getKeys(false).isEmpty()) {
            plugin.getLogger().warning("Verify review-payments in tournament.yml against Vault history.");
        }
        loadState();
        this.ticker = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public synchronized boolean start(int minutes, TournamentMode newMode) {
        if (active) return false;
        long now = System.currentTimeMillis();
        this.active = true;
        this.mode = newMode == null ? TournamentMode.POINTS : newMode;
        this.startedAt = now;
        this.endsAt = now + Math.max(1, minutes) * 60_000L;
        this.entries.clear();
        if (!saveState()) { active = false; return false; }

        broadcast(Component.text("✦ FISHING TOURNAMENT STARTED ✦", NamedTextColor.AQUA));
        broadcast(Component.text("Mode: " + mode.displayName() + " • Duration: " + Math.max(1, minutes) + " minutes", NamedTextColor.GRAY));
        broadcast(Component.text("Every successful CdrMoonFishing catch counts automatically.", NamedTextColor.DARK_GRAY));
        return true;
    }

    public synchronized void recordCatch(Player player, FishDefinition fish, double weight) {
        if (!active) return;
        long now = System.currentTimeMillis();
        if (now >= endsAt) {
            finish(true);
            return;
        }

        Entry entry = entries.computeIfAbsent(player.getUniqueId(), ignored -> new Entry(player.getUniqueId(), player.getName()));
        entry.name = player.getName();
        entry.catches++;
        entry.totalWeight += weight;
        entry.biggestWeight = Math.max(entry.biggestWeight, weight);
        entry.points += pointsFor(fish, weight);
        saveState();

        player.sendActionBar(Component.text("Tournament • " + mode.displayName() + ": " + formatScore(score(entry)), NamedTextColor.AQUA));
    }

    private void tick() {
        synchronized (this) {
            long now = System.currentTimeMillis();
            if (active && now >= endsAt) {
                finish(true);
            }
            if (now - lastPendingRetry >= 60_000L) {
                lastPendingRetry = now;
                retryPendingRewards();
            }
        }
    }

    public synchronized List<RankedEntry> ranking() {
        List<Entry> copy = new ArrayList<>(entries.values());
        Comparator<Entry> comparator = Comparator
                .comparingDouble((Entry entry) -> score(entry)).reversed()
                .thenComparing(Comparator.comparingDouble((Entry entry) -> entry.biggestWeight).reversed())
                .thenComparing(Comparator.comparingInt((Entry entry) -> entry.catches).reversed())
                .thenComparing(entry -> entry.name, String.CASE_INSENSITIVE_ORDER);
        copy.sort(comparator);

        List<RankedEntry> result = new ArrayList<>();
        for (int i = 0; i < copy.size(); i++) {
            Entry entry = copy.get(i);
            result.add(new RankedEntry(
                    i + 1,
                    entry.uuid,
                    entry.name,
                    score(entry),
                    entry.catches,
                    entry.totalWeight,
                    entry.biggestWeight,
                    entry.points
            ));
        }
        return List.copyOf(result);
    }

    public synchronized boolean stopWithRewards() {
        if (!active) return false;
        return finish(true);
    }

    public synchronized boolean cancel() {
        if (!active) return false;
        active = false;
        if (!saveState()) { active = true; return false; }
        entries.clear();
        startedAt = 0L;
        endsAt = 0L;
        broadcast(Component.text("Fishing tournament cancelled. No rewards were paid.", NamedTextColor.RED));
        return true;
    }

    private boolean finish(boolean rewardWinners) {
        if (!active) return false;
        List<RankedEntry> ranking = ranking();
        long finishedAt = System.currentTimeMillis();
        List<RankedEntry> winners = ranking.subList(0, Math.min(3, ranking.size()));
        Map<String, Object> previous = new LinkedHashMap<>();
        for (RankedEntry winner : winners) {
            double reward = rewardForPlace(winner.place());
            if (!rewardWinners || !(reward > 0) || !Double.isFinite(reward)) continue;
            String path = "pending-rewards." + winner.uuid();
            previous.put(path + ".amount", state.get(path + ".amount"));
            previous.put(path + ".name", state.get(path + ".name"));
            state.set(path + ".name", winner.name());
            state.set(path + ".amount", state.getDouble(path + ".amount") + reward);
        }

        // Closing the event and queuing all prizes is one atomic replacement.
        active = false;
        if (!saveState()) {
            previous.forEach(state::set);
            active = true;
            return false;
        }
        archive(ranking, finishedAt);
        entries.clear();
        startedAt = endsAt = 0L;
        broadcast(Component.text("Turnamen memancing selesai!", NamedTextColor.GOLD));
        if (winners.isEmpty()) broadcast(Component.text("Tidak ada tangkapan.", NamedTextColor.GRAY));
        for (RankedEntry winner : winners) {
            broadcast(Component.text("#" + winner.place() + " " + winner.name() + " • " + formatScore(winner.score()),
                    winner.place() == 1 ? NamedTextColor.YELLOW : NamedTextColor.AQUA));
        }
        lastPendingRetry = finishedAt;
        retryPendingRewards();
        return true;
    }

    private void retryPendingRewards() {
        ConfigurationSection queue = state.getConfigurationSection("pending-rewards");
        if (queue == null || !economy.ensureReady()) return;
        for (String key : new ArrayList<>(queue.getKeys(false))) {
            UUID uuid;
            try { uuid = UUID.fromString(key); }
            catch (IllegalArgumentException ex) { continue; }
            String path = "pending-rewards." + key;
            double amount = state.getDouble(path + ".amount");
            OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
            if (RewardTransfer.pay(state, path + ".amount", uuid, this::saveState,
                    value -> economy.deposit(player, value), plugin.getLogger())) {
                Player online = Bukkit.getPlayer(uuid);
                if (online != null) online.sendMessage(Component.text("Hadiah turnamen diterima: "
                        + economy.format(amount), NamedTextColor.GREEN));
            }
        }
    }

    private double pointsFor(FishDefinition fish, double weight) {
        double rarity = plugin.getConfig().getDouble("tournament.points.rarity." + fish.rarity().name(), defaultRarityPoints(fish.rarity()));
        double weightMultiplier = plugin.getConfig().getDouble("tournament.points.weight-multiplier", 0.25);
        return Math.max(0.0, rarity + (weight * Math.max(0.0, weightMultiplier)));
    }

    private double defaultRarityPoints(FishRarity rarity) {
        return switch (rarity) {
            case COMMON -> 1.0;
            case UNCOMMON -> 3.0;
            case RARE -> 8.0;
            case EPIC -> 20.0;
            case LEGENDARY -> 60.0;
        };
    }

    private double score(Entry entry) {
        return switch (mode) {
            case POINTS -> entry.points;
            case TOTAL_WEIGHT -> entry.totalWeight;
            case BIGGEST -> entry.biggestWeight;
        };
    }

    public String formatScore(double value) {
        return switch (mode) {
            case POINTS -> String.format(Locale.US, "%.2f pts", value);
            case TOTAL_WEIGHT, BIGGEST -> String.format(Locale.US, "%.2f kg", value);
        };
    }

    private double rewardForPlace(int place) {
        if (!plugin.getConfig().getBoolean("tournament.rewards.enabled", true)) return 0.0;
        return switch (place) {
            case 1 -> plugin.getConfig().getDouble("tournament.rewards.first", 5000.0);
            case 2 -> plugin.getConfig().getDouble("tournament.rewards.second", 2500.0);
            case 3 -> plugin.getConfig().getDouble("tournament.rewards.third", 1000.0);
            default -> 0.0;
        };
    }

    private void archive(List<RankedEntry> ranking, long finishedAt) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(historyFile);
        String root = "history." + finishedAt;
        yaml.set(root + ".mode", mode.name());
        yaml.set(root + ".started-at", startedAt);
        yaml.set(root + ".finished-at", finishedAt);
        yaml.set(root + ".participants", ranking.size());
        for (RankedEntry ranked : ranking) {
            String path = root + ".ranking." + ranked.place();
            yaml.set(path + ".uuid", ranked.uuid().toString());
            yaml.set(path + ".name", ranked.name());
            yaml.set(path + ".score", ranked.score());
            yaml.set(path + ".catches", ranked.catches());
            yaml.set(path + ".total-weight", ranked.totalWeight());
            yaml.set(path + ".biggest-weight", ranked.biggestWeight());
            yaml.set(path + ".points", ranked.points());
            yaml.set(path + ".reward", rewardForPlace(ranked.place()));
        }
        try {
            AtomicYaml.write(historyFile, yaml.saveToString());
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save tournament history: " + ex.getMessage());
        }
    }

    private void loadState() {
        if (!stateFile.exists()) return;
        YamlConfiguration yaml = state;
        this.active = yaml.getBoolean("active", false);
        this.mode = TournamentMode.parse(yaml.getString("mode", "POINTS"));
        this.startedAt = yaml.getLong("started-at", 0L);
        this.endsAt = yaml.getLong("ends-at", 0L);

        ConfigurationSection entrySection = yaml.getConfigurationSection("entries");
        if (active && entrySection != null) {
            for (String rawUuid : entrySection.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(rawUuid);
                    String path = "entries." + rawUuid;
                    Entry entry = new Entry(uuid, yaml.getString(path + ".name", rawUuid.substring(0, 8)));
                    entry.catches = yaml.getInt(path + ".catches", 0);
                    entry.totalWeight = yaml.getDouble(path + ".total-weight", 0.0);
                    entry.biggestWeight = yaml.getDouble(path + ".biggest-weight", 0.0);
                    entry.points = yaml.getDouble(path + ".points", 0.0);
                    entries.put(uuid, entry);
                } catch (IllegalArgumentException ignored) {
                    plugin.getLogger().warning("Ignoring invalid tournament UUID: " + rawUuid);
                }
            }
        }

    }

    private boolean saveState() {
        YamlConfiguration yaml = state;
        yaml.set("entries", null);
        ConfigurationSection queue = state.getConfigurationSection("pending-rewards");
        if (queue != null) {
            for (String key : queue.getKeys(false)) {
                if (!queue.contains(key + ".amount")) queue.set(key, null);
            }
        }
        yaml.set("active", active);
        yaml.set("mode", mode.name());
        yaml.set("started-at", active ? startedAt : 0L);
        yaml.set("ends-at", active ? endsAt : 0L);
        for (Entry entry : active ? entries.values() : List.<Entry>of()) {
            String path = "entries." + entry.uuid;
            yaml.set(path + ".name", entry.name);
            yaml.set(path + ".catches", entry.catches);
            yaml.set(path + ".total-weight", entry.totalWeight);
            yaml.set(path + ".biggest-weight", entry.biggestWeight);
            yaml.set(path + ".points", entry.points);
        }
        try {
            AtomicYaml.write(stateFile, yaml.saveToString());
            return true;
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().severe("Could not save tournament state: " + ex);
            return false;
        }
    }

    private void broadcast(Component component) {
        plugin.getServer().getConsoleSender().sendMessage(component);
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            player.sendMessage(component);
        }
    }

    public synchronized boolean isActive() { return active; }
    public synchronized TournamentMode mode() { return mode; }
    public synchronized long startedAt() { return startedAt; }
    public synchronized long endsAt() { return endsAt; }
    public synchronized long remainingMillis() { return active ? Math.max(0L, endsAt - System.currentTimeMillis()) : 0L; }
    public synchronized int participantCount() { return entries.size(); }
    public synchronized int reviewCount() {
        ConfigurationSection review = state.getConfigurationSection("review-payments");
        return review == null ? 0 : review.getKeys(false).size();
    }

    public synchronized int pendingRewardCount() { return state.isConfigurationSection("pending-rewards") ? state.getConfigurationSection("pending-rewards").getKeys(false).size() : 0; }

    public void shutdown() {
        if (ticker != null) ticker.cancel();
        synchronized (this) {
            saveState();
        }
    }

    private static final class Entry {
        private final UUID uuid;
        private String name;
        private int catches;
        private double totalWeight;
        private double biggestWeight;
        private double points;

        private Entry(UUID uuid, String name) {
            this.uuid = uuid;
            this.name = name;
        }
    }



    public record RankedEntry(
            int place,
            UUID uuid,
            String name,
            double score,
            int catches,
            double totalWeight,
            double biggestWeight,
            double points
    ) {}
}
