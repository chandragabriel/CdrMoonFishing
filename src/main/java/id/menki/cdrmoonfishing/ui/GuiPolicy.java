package id.menki.cdrmoonfishing.ui;

import java.util.Locale;
import java.util.UUID;

public record GuiPolicy(boolean background, boolean icons) {
    static final GuiPolicy VANILLA = new GuiPolicy(false, false);

    static boolean accepts(String configured, UUID id) {
        return configured.isBlank() || configured.trim().equalsIgnoreCase(id.toString());
    }

    static GuiPolicy choose(String mode, boolean provider, boolean nativeOnly, String status,
                            boolean pinned, boolean fallback, boolean background, boolean icons) {
        if (!provider || nativeOnly) return VANILLA;
        boolean unknownAllowed = !pinned && !fallback && status == null;
        return switch (mode.trim().toUpperCase(Locale.ROOT)) {
            case "AUTO" -> "SUCCESSFULLY_LOADED".equals(status) ? new GuiPolicy(background, icons) : VANILLA;
            case "CUSTOM" -> "SUCCESSFULLY_LOADED".equals(status) || unknownAllowed
                    ? new GuiPolicy(background, icons) : VANILLA;
            default -> VANILLA;
        };
    }
}
