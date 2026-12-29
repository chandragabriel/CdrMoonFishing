package id.menki.cdrmoonfishing.ui;

import id.menki.cdrmoonfishing.CdrMoonFishing;
import id.menki.cdrmoonfishing.fishing.FishingSession;
import id.menki.cdrmoonfishing.model.EncounterPhase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.Locale;

/**
 * Lane-style action bar renderer for active fishing encounters.
 * FishingManager owns gameplay state; this class only visualizes it.
 */
public final class FishingActionBarRenderer {
    private static final TextColor SAFE = TextColor.color(0xB3A371);
    private static final TextColor WARNING = TextColor.color(0x8A8174);
    private static final TextColor DANGER = TextColor.color(0x934F4F);
    private static final TextColor FRAME = TextColor.color(0xB79B66);
    private static final TextColor MARKER = TextColor.color(0xE8E2D6);
    private static final TextColor PROGRESS = TextColor.color(0xD5B574);

    private final CdrMoonFishing plugin;

    public FishingActionBarRenderer(CdrMoonFishing plugin) {
        this.plugin = plugin;
    }

    private String[] sprites;
    private long retryAt;

    private String[] sprites(org.bukkit.entity.Player player) {
        if (!player.hasResourcePack() || !plugin.getServer().getPluginManager().isPluginEnabled("ItemsAdder")
                || !plugin.getConfig().getBoolean("ui.action-bar.use-itemsadder", true)) return null;
        long now = System.currentTimeMillis();
        if (now < retryAt) return sprites;
        retryAt = now + 10000;
        sprites = null;
        try {
            Class<?> api = Class.forName("dev.lone.itemsadder.api.FontImages.FontImageWrapper");
            String[] names = {"tension_safe", "tension_warning", "tension_danger",
                    "tension_safe_marker", "tension_warning_marker", "tension_danger_marker",
                    "tension_left_cap", "tension_right_cap", "progress_filled", "progress_empty",
                    "fishing_bite", "fishing_catch"};
            String[] values = new String[15];
            var ctor = api.getConstructor(String.class);
            var exists = api.getMethod("exists");
            var get = api.getMethod("getString");
            for (int i = 0; i < names.length; i++) {
                Object image = ctor.newInstance("vephilim_fishing:" + names[i]);
                if (!Boolean.TRUE.equals(exists.invoke(image))) return null;
                values[i] = (String) get.invoke(image);
                if (values[i] == null || values[i].isBlank()) return null;
            }
            // Each bitmap advances nine pixels. Undo the gap, rewind to the
            // centered progress row, then restore the original total width.
            var shift = api.getMethod("applyPixelsOffsetToString", String.class, int.class);
            int margin = (segments() + 2 - 10) * 4;
            int[] offsets = {-1, -margin - 81, margin};
            for (int i = 0; i < offsets.length; i++) {
                String move = ((String) shift.invoke(null, "X", offsets[i])).replace("X", "");
                if (move.isEmpty()) return null;
                values[12 + i] = move;
            }
            sprites = values;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            // Optional provider or older API. Keep the native HUD playable.
        }
        return sprites;
    }

    private int segments() {
        return Math.max(12, Math.min(40, plugin.getConfig().getInt("ui.action-bar.segments", 20)));
    }

    public Component cue(org.bukkit.entity.Player player, boolean caught, String label) {
        String[] icons = sprites(player);
        return Component.text(icons == null ? "" : icons[caught ? 11 : 10] + " ", NamedTextColor.WHITE)
                .append(Component.text(label, FishingTheme.IVORY));
    }

    public Component render(org.bukkit.entity.Player player, FishingSession session) {
        String[] icons = sprites(player);
        if (icons == null) return render(session);
        int count = segments();
        double[] safe = safeRange(session);
        double low = plugin.getConfig().getDouble("minigame.danger-low", 5);
        double high = plugin.getConfig().getDouble("minigame.danger-high", 95);
        int marker = (int) Math.round(session.tension() * (count - 1) / 100);
        StringBuilder bar = new StringBuilder(icons[6]);
        for (int i = 0; i < count; i++) {
            double pos = i == marker ? session.tension() : i * 100.0 / (count - 1);
            int zone = pos <= low || pos >= high ? 2 : pos >= safe[0] && pos <= safe[1] ? 0 : 1;
            bar.append(icons[12]).append(icons[zone + (i == marker ? 3 : 0)]);
        }
        bar.append(icons[12]).append(icons[7]);
        if (plugin.getConfig().getBoolean("ui.action-bar.show-catch-progress", true)) {
            bar.append(icons[13]);
            for (int i = 0; i < 10; i++) {
                if (i > 0) bar.append(icons[12]);
                bar.append(icons[i < (int) (session.progress() / 10) ? 8 : 9]);
            }
            bar.append(icons[14]);
        }
        return Component.text(bar.toString(), NamedTextColor.WHITE);
    }

    public Component render(FishingSession session) {
        int segments = Math.max(12, Math.min(40,
                plugin.getConfig().getInt("ui.action-bar.segments", 20)));
        String safeGlyph = glyph("ui.action-bar.safe-segment", "█");
        String warningGlyph = glyph("ui.action-bar.warning-segment", "▒");
        String dangerGlyph = glyph("ui.action-bar.danger-segment", "░");
        String markerGlyph = glyph("ui.action-bar.marker", "│");
        String leftFrame = plugin.getConfig().getString("ui.action-bar.left-frame", "[");
        String rightFrame = plugin.getConfig().getString("ui.action-bar.right-frame", "]");
        String prefix = plugin.getConfig().getString("ui.action-bar.prefix", "");
        if ("🎣 ".equals(prefix)) prefix = "";

        double tension = clamp(session.tension(), 0.0, 100.0);
        double[] safe = safeRange(session);
        double dangerLow = clamp(plugin.getConfig().getDouble("minigame.danger-low", 5.0), 0.0, 100.0);
        double dangerHigh = clamp(plugin.getConfig().getDouble("minigame.danger-high", 95.0), 0.0, 100.0);

        int markerIndex = (int) Math.round((tension / 100.0) * (segments - 1));
        markerIndex = Math.max(0, Math.min(segments - 1, markerIndex));

        Component lane = Component.text(prefix == null ? "" : prefix, FishingTheme.GOLD)
                .append(Component.text(leftFrame == null ? "[" : leftFrame, FRAME));

        for (int index = 0; index < segments; index++) {
            double position = segments <= 1 ? 0.0 : (index * 100.0 / (segments - 1));
            if (index == markerIndex) {
                lane = lane.append(Component.text(markerGlyph, MARKER).decorate(TextDecoration.BOLD));
                continue;
            }

            if (position <= dangerLow || position >= dangerHigh) {
                lane = lane.append(Component.text(dangerGlyph, DANGER));
            } else if (position >= safe[0] && position <= safe[1]) {
                lane = lane.append(Component.text(safeGlyph, SAFE));
            } else {
                lane = lane.append(Component.text(warningGlyph, WARNING));
            }
        }

        lane = lane.append(Component.text(rightFrame == null ? "]" : rightFrame, FRAME));

        if (plugin.getConfig().getBoolean("ui.action-bar.show-catch-progress", true)) {
            int filled = (int) (clamp(session.progress(), 0, 100) / 10);
            lane = lane.append(Component.text("  " + "|".repeat(filled), PROGRESS))
                    .append(Component.text("|".repeat(10 - filled), NamedTextColor.DARK_GRAY));
        }

        if (plugin.getConfig().getBoolean("ui.action-bar.show-tension-percent", false)) {
            lane = lane.append(Component.text(String.format(Locale.US, "  T %.0f%%", tension), NamedTextColor.GRAY));
        }

        if (plugin.getConfig().getBoolean("ui.action-bar.show-state", false)) {
            EncounterPhase phase = session.fish().phaseAt(session.progress());
            String state = phase == null ? session.fish().behavior().displayName() : phase.displayName();
            lane = lane.append(Component.text("  " + state, NamedTextColor.LIGHT_PURPLE));
        }

        return lane;
    }

    private double[] safeRange(FishingSession session) {
        double min = plugin.getConfig().getDouble("minigame.perfect-min", 35.0);
        double max = plugin.getConfig().getDouble("minigame.perfect-max", 70.0);
        EncounterPhase phase = session.fish().phaseAt(session.progress());
        if (phase != null) {
            min += phase.safeMinOffset();
            max += phase.safeMaxOffset();
        }
        min = clamp(min, 0.0, 95.0);
        max = clamp(max, 5.0, 100.0);
        if (max - min < 5.0) {
            max = Math.min(100.0, min + 5.0);
            if (max - min < 5.0) min = Math.max(0.0, max - 5.0);
        }
        return new double[]{min, max};
    }

    private String glyph(String path, String fallback) {
        String value = plugin.getConfig().getString(path, fallback);
        if (value == null || value.isBlank()) return fallback;
        return value.substring(0, value.offsetByCodePoints(0, 1));
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
