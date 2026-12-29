package id.menki.cdrmoonfishing.economy;

import org.bukkit.configuration.file.YamlConfiguration;

import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleFunction;
import java.util.logging.Logger;

/** Only definite rejections go back into the automatic retry queue. */
public final class RewardTransfer {
    private RewardTransfer() {}

    public static boolean pay(YamlConfiguration data, String pending, UUID player,
                              BooleanSupplier save, DoubleFunction<VaultEconomyHook.DepositResult> deposit,
                              Logger logger) {
        double amount = data.getDouble(pending);
        if (!Double.isFinite(amount) || amount <= 0) return false;
        String marker = "review-payments." + UUID.randomUUID();
        data.set(pending, null);
        data.set(marker + ".player", player.toString());
        data.set(marker + ".amount", amount);
        data.set(marker + ".time", System.currentTimeMillis());
        if (!save.getAsBoolean()) {
            data.set(marker, null);
            data.set(pending, amount);
            return false;
        }

        VaultEconomyHook.DepositResult result;
        try {
            result = deposit.apply(amount);
        } catch (RuntimeException ex) {
            logger.severe("Check " + marker + " for " + player + ": " + ex);
            return false;
        }
        if (result.uncertain()) {
            logger.severe("Verify Vault history for " + player + " amount=" + amount + " " + marker);
            return false;
        }
        data.set(marker, null);
        if (!result.success()) data.set(pending, data.getDouble(pending) + amount);
        if (!save.getAsBoolean()) {
            logger.severe("Verify " + marker + " for " + player + ", amount=" + amount
                    + ", Vault success=" + result.success());
        }
        return result.success();
    }
}
