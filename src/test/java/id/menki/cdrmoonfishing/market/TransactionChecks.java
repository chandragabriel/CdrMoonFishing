package id.menki.cdrmoonfishing.market;

import id.menki.cdrmoonfishing.economy.RewardTransfer;
import id.menki.cdrmoonfishing.economy.VaultEconomyHook.DepositResult;
import id.menki.cdrmoonfishing.storage.AtomicYaml;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Logger;

public final class TransactionChecks {
    private static final Logger log = Logger.getAnonymousLogger();
    private static int checks;

    public static void main(String[] args) throws IOException {
        log.setUseParentHandlers(false);
        Path dir = Files.createTempDirectory("fishing-checks");
        try {
            File file = dir.resolve("sold.yml").toFile();
            AtomicYaml.write(file, "sold: [legacy]\n");
            SoldCatchLedger ledger = new SoldCatchLedger(file, log);
            check(ledger.isSold("legacy"));
            check(!ledger.update(List.of("a", "a"), true) && ledger.size() == 1);
            check(!ledger.update(List.of("a", "legacy"), true) && !ledger.isSold("a"));
            List<String> batch = java.util.stream.IntStream.range(0, 36).mapToObj(i -> "id" + i).toList();
            check(ledger.update(batch, true));
            ledger.reload();
            check(ledger.size() == 37 && !ledger.markSold("id0"));
            check(ledger.update(batch, false));
            ledger.reload();
            check(ledger.size() == 1 && ledger.isSold("legacy"));
            Files.delete(file.toPath());
            Files.createDirectory(file.toPath());
            check(!ledger.update(batch, true) && ledger.size() == 1);
            Files.delete(file.toPath());
            AtomicYaml.write(file, "other: []");
            try { ledger.reload(); throw new AssertionError("corrupt ledger accepted"); }
            catch (IllegalStateException expected) { check(ledger.isSold("legacy")); }

            UUID player = UUID.randomUUID();
            for (String key : List.of("pending-money", "pending-rewards." + player + ".amount")) {
                YamlConfiguration data = new YamlConfiguration();
                data.set(key, 75.0);
                check(!RewardTransfer.pay(data, key, player, () -> false, amt -> {
                    throw new AssertionError("paid without checkpoint");
                }, log) && data.getDouble(key) == 75);
                check(!RewardTransfer.pay(data, key, player, () -> save(file, data),
                        amt -> new DepositResult(false, "declined"), log));
                check(AtomicYaml.read(file).getDouble(key) == 75);
                check(RewardTransfer.pay(data, key, player, () -> save(file, data), amt -> {
                    YamlConfiguration crash = AtomicYaml.read(file);
                    check(!crash.contains(key) && amt == 75);
                    check(crash.getConfigurationSection("review-payments").getKeys(false).size() == 1);
                    check(!RewardTransfer.pay(crash, key, player, () -> true, value -> {
                        throw new AssertionError("replayed payment");
                    }, log));
                    return new DepositResult(true, null);
                }, log));
                check(!AtomicYaml.read(file).contains(key));
                data.set(key, 45);
                check(!RewardTransfer.pay(data, key, player, () -> save(file, data),
                        amt -> new DepositResult(false, "unknown", true), log));
                check(!AtomicYaml.read(file).contains(key));
                check(AtomicYaml.read(file).getConfigurationSection("review-payments").getKeys(false).size() == 1);
                data.set(key, 50);
                int[] writes = {0};
                check(RewardTransfer.pay(data, key, player, () -> ++writes[0] == 1 && save(file, data),
                        amt -> new DepositResult(true, null), log));
                check(!AtomicYaml.read(file).contains(key));
            }
            System.out.println("PASS " + checks + " transaction checks");
        } finally {
            try (var paths = Files.list(dir)) {
                for (Path path : paths.toList()) Files.delete(path);
            }
            Files.delete(dir);
        }
    }

    private static boolean save(File file, YamlConfiguration data) {
        try { AtomicYaml.write(file, data.saveToString()); return true; }
        catch (IOException ex) { throw new UncheckedIOException(ex); }
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Failed check " + (checks + 1));
        checks++;
    }
}
