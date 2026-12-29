package id.menki.cdrmoonfishing.integration;

import id.menki.cdrmoonfishing.CdrMoonFishing;
import id.menki.cdrmoonfishing.api.FishingCatchEvent;
import id.menki.cdrmoonfishing.model.FishRarity;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.*;

public final class FisherProgress {
    private final CdrMoonFishing plugin;
    private List<Goal> goals = List.of();
    public FisherProgress(CdrMoonFishing plugin) { this.plugin = plugin; reload(); }

    public record Goal(String id, String name, String species, FishRarity minimum, double minKg,
                       int count, double totalKg, String event) {
        static Goal parse(Map<?, ?> row) {
            String id = Objects.toString(row.get("id"), "");
            String event = Objects.toString(row.get("event"), "");
            int count = Integer.parseInt(Objects.toString(row.get("count"), "0"));
            double total = Double.parseDouble(Objects.toString(row.get("total-kg"), "0"));
            double min = Double.parseDouble(Objects.toString(row.get("min-kg"), "0"));
            if (!id.matches("[a-z0-9_-]{1,48}") || count < 0 || total < 0 || min < 0 ||
                    !Double.isFinite(total + min) || (total == 0 && count == 0) ||
                    (!event.isEmpty() && !event.matches("[a-zA-Z0-9_/-]+[.][a-zA-Z0-9_-]+")))
                throw new IllegalArgumentException(id);
            return new Goal(id, Objects.toString(row.get("name"), id), Objects.toString(row.get("species"), "*"),
                    FishRarity.valueOf(Objects.toString(row.get("min-rarity"), "COMMON").toUpperCase(Locale.ROOT)),
                    min, count, total, event);
        }
        String path() { return "fisher.goals." + id + "."; }
        boolean advance(YamlConfiguration data, String fish, FishRarity rarity, double kg) {
            String key = path();
            if (data.getBoolean(key + "done") || !Double.isFinite(kg) || kg < minKg ||
                    (!species.equals("*") && !species.equalsIgnoreCase(fish)) || rarity.ordinal() < minimum.ordinal()) return false;
            int n = data.getInt(key + "count") + 1;
            double sum = Math.round((data.getDouble(key + "kg") + kg) * 100) / 100.0;
            data.set(key + "count", n);
            data.set(key + "kg", sum);
            if (n < count || sum < totalKg) return false;
            data.set(key + "done", true);
            return true;
        }
        public List<String> lines(YamlConfiguration data) {
            List<String> lines = new ArrayList<>();
            lines.add("Spesies " + (species.equals("*") ? "semua" : species));
            lines.add("Minimal " + minimum.displayName() + " • " + minKg + " kg per ikan");
            if (count > 0) lines.add("Jumlah " + data.getInt(path()+"count") + "/" + count);
            if (totalKg > 0) lines.add("Berat " + data.getDouble(path()+"kg") + "/" + totalKg + " kg");
            lines.add(data.getBoolean(path()+"done") ? "Selesai" : "Berlangsung");
            return lines;
        }
    }

    public List<Goal> goals() { return goals; }

    public void reload() {
        var valid = new LinkedHashMap<String,Goal>();
        if (plugin.getConfig().getBoolean("quests.enabled", true)) {
            for (var row : plugin.getConfig().getMapList("quests.objectives")) {
                try {
                    Goal goal = Goal.parse(row);
                    if (!goal.species.equals("*") && plugin.getFishRegistry().get(goal.species) == null)
                        throw new IllegalArgumentException();
                    if (valid.putIfAbsent(goal.id, goal) != null) throw new IllegalArgumentException();
                } catch (IllegalArgumentException bad) {
                    plugin.getLogger().warning("Misi tidak valid atau ID duplikat: " + row.get("id"));
                }
            }
        }
        goals = List.copyOf(valid.values());
    }

    // The host embeds and relocates its SDK. No shaded types cross plugin class loaders.
    public String profession(Player player) {
        var host = Bukkit.getPluginManager().getPlugin("VephilimProfessions");
        if (host == null || !host.isEnabled()) return "";
        try {
            return queryProfile(host, player.getUniqueId());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException incompatible) {
            return "";
        }
    }

    static String queryProfile(Object host, UUID uuid) throws ReflectiveOperationException {
        var request = host.getClass().getMethod("aruApiBridgeV1", Map.class);
        Map<String,String> query = new HashMap<>(Map.of("protocol","1","action","probe",
                "capability","vephilim.professions","major","1"));
        Object probe = request.invoke(host, Map.copyOf(query));
        if (!(probe instanceof Map<?,?> result) || !"OK".equals(result.get("status"))) return "";
        query.put("action","call");
        query.put("data.operation","profile");
        query.put("data.uuid",uuid.toString());
        Object read = request.invoke(host, Map.copyOf(query));
        if (read instanceof Map<?,?> data && "OK".equals(data.get("status")) &&
                "ASSIGNED".equals(data.get("data.state")) && data.get("data.profession") instanceof String id)
            return id;
        return "";
    }

    static long xp(double base, double multiplier, double weight) {
        if (!Double.isFinite(base + multiplier + weight) || weight <= 0) return 0;
        return Math.min(1000000, Math.round(Math.max(0, base) + Math.max(0, multiplier) * weight));
    }

    static boolean claim(YamlConfiguration data, UUID id) {
        var recent = data.getStringList("fisher.recent");
        if (recent.contains(id.toString())) return false;
        recent.add(id.toString());
        data.set("fisher.recent", new ArrayList<>(recent.subList(Math.max(0, recent.size()-32), recent.size())));
        return true;
    }

    // Internal completion path only. Reposted Bukkit notifications never grant XP.
    public void record(FishingCatchEvent caught) {
        Player player = caught.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) return;
        var config = plugin.getConfig();
        var stats = plugin.getPlayerStatsManager();
        var data = stats.fishingProgress(player.getUniqueId());
        if (goals.isEmpty() && !config.getBoolean("fisher.enabled", true)) return;
        if (!claim(data, caught.getCatchId())) return;
        stats.progressChanged(player.getUniqueId());
        var required = config.getStringList("fisher.required-professions");
        if (config.getBoolean("fisher.enabled", true) && (required.isEmpty() || eligible(required, profession(player)))) {
            long gain = xp(config.getDouble("fisher.xp-by-rarity." + caught.getRarity().name()),
                    config.getDouble("fisher.xp-per-kg"), caught.getWeightKg());
            long current = Math.max(0, data.getLong("fisher.xp"));
            data.set("fisher.xp", current + Math.min(gain, Long.MAX_VALUE-current));
        }
        List<Goal> completed = goals.stream().filter(g -> g.advance(data, caught.getFishId(),
                caught.getRarity(), caught.getWeightKg())).toList();
        if (completed.isEmpty()) return;
        boolean external = config.getBoolean("quests.betonquest") && completed.stream().anyMatch(g -> !g.event.isEmpty());
        if (external && !stats.checkpoint(player.getUniqueId())) {
            plugin.getLogger().severe("Misi gagal disimpan, event ditahan: " + player.getUniqueId() + " " + completed);
            return;
        }
        for (Goal goal : completed) {
            player.sendMessage("§6Misi memancing selesai • §f" + goal.name);
            if (external && !goal.event.isEmpty()) dispatch(player, goal.event);
        }
    }

    static boolean eligible(List<String> required, String profession) {
        return !profession.isBlank() && required.stream().anyMatch(profession::equalsIgnoreCase);
    }

    private void dispatch(Player player, String event) {
        var provider = Bukkit.getPluginManager().getPlugin("BetonQuest");
        var cmd = Bukkit.getPluginCommand("betonquest:q");
        if (cmd == null) cmd = Bukkit.getPluginCommand("q");
        try {
            if (provider != null && provider.isEnabled() && cmd != null && cmd.getPlugin() == provider
                    && cmd.execute(Bukkit.getConsoleSender(), "q", new String[]{"event",player.getName(),event})) return;
        } catch (RuntimeException ex) {
            plugin.getLogger().warning(ex.toString());
        }
        plugin.getLogger().warning("Periksa event BetonQuest " + event + " untuk " + player.getUniqueId() + " (tanpa retry).");
    }
}
