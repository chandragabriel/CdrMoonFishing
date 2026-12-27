package id.menki.cdrmoonfishing.market;

import id.menki.cdrmoonfishing.storage.AtomicYaml;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Logger;

public final class SoldCatchLedger {
    private final Logger logger;
    private final File file;
    private final Set<String> sold = new LinkedHashSet<>();
    private YamlConfiguration yaml;

    public SoldCatchLedger(JavaPlugin plugin) {
        this(new File(plugin.getDataFolder(), "sold-catches.yml"), plugin.getLogger());
    }

    SoldCatchLedger(File file, Logger logger) {
        this.file = file;
        this.logger = logger;
        reload();
    }

    public void reload() {
        YamlConfiguration next = AtomicYaml.read(file);
        if (file.exists() && (!next.isList("sold") || next.getList("sold").stream()
                .anyMatch(value -> !(value instanceof String s) || s.isBlank()))) {
            throw new IllegalStateException("Invalid sold list in " + file);
        }
        yaml = next;
        sold.clear();
        sold.addAll(yaml.getStringList("sold"));
    }

    public boolean isSold(String uid) { return uid != null && sold.contains(uid); }
    public int size() { return sold.size(); }
    public boolean markSold(String uid) { return uid != null && update(List.of(uid), true); }
    public boolean unmarkSold(String uid) { return uid != null && update(List.of(uid), false); }

    boolean update(Collection<String> ids, boolean reserve) {
        if (ids.isEmpty()) return true;
        Set<String> seen = new HashSet<>();
        for (String uid : ids) {
            if (uid == null || uid.isBlank() || !seen.add(uid) || sold.contains(uid) == reserve) return false;
        }
        if (reserve) sold.addAll(ids);
        else ids.forEach(sold::remove);
        try {
            yaml.set("sold", new ArrayList<>(sold));
            AtomicYaml.write(file, yaml.saveToString());
            return true;
        } catch (IOException | RuntimeException ex) {
            if (reserve) ids.forEach(sold::remove);
            else sold.addAll(ids);
            logger.severe("Cannot persist sale (reserve=" + reserve + ", ids=" + ids + "): " + ex);
            return false;
        }
    }
}
