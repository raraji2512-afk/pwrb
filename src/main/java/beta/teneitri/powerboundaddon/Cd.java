package beta.teneitri.powerboundaddon;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Cooldowns for the add-on's powers. Honours the main plugin's shard cooldown upgrades. */
final class Cd {
    private static final Map<String, Long> MAP = new ConcurrentHashMap<>();

    private Cd() {}

    static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replace(" ", "").replace("_", "").replace("-", "");
    }

    private static String k(UUID id, String key) {
        return id + "|" + norm(key);
    }

    static long remaining(Player p, String key) {
        String k = k(p.getUniqueId(), key);
        Long until = MAP.get(k);
        if (until == null) return 0L;
        long left = until - System.currentTimeMillis();
        if (left <= 0) {
            MAP.remove(k);
            return 0L;
        }
        return left;
    }

    static boolean ready(Player p, String key, String label) {
        long left = remaining(p, key);
        if (left > 0) {
            U.msg(p, NamedTextColor.RED, label + " is on cooldown: " + fmt(left));
            return false;
        }
        return true;
    }

    /** Starts a cooldown of {@code seconds}, shortened by the player's shard upgrades. */
    static void start(Player p, String key, double seconds) {
        double reduction = Old.reduction(p);
        long ms = Math.max(500L, Math.round(seconds * 1000.0 * (1.0 - reduction)));
        MAP.put(k(p.getUniqueId(), key), System.currentTimeMillis() + ms);
    }

    static void reduce(Player p, String key, long ms) {
        String k = k(p.getUniqueId(), key);
        Long until = MAP.get(k);
        if (until == null) return;
        long now = System.currentTimeMillis();
        long next = until - ms;
        if (next <= now) MAP.remove(k);
        else MAP.put(k, next);
    }

    static void clear(UUID id, String key) {
        String nk = norm(key);
        if (nk.equals("all")) {
            String prefix = id + "|";
            MAP.keySet().removeIf(s -> s.startsWith(prefix));
        } else {
            MAP.remove(id + "|" + nk);
        }
    }

    static String fmt(long ms) {
        double s = ms / 1000.0;
        if (s >= 60) {
            long m = (long) (s / 60);
            long rest = Math.round(s - m * 60);
            return m + "m " + rest + "s";
        }
        return String.format(Locale.ROOT, "%.1fs", s);
    }

    private static File file() {
        return new File(PowerboundMain.get().getDataFolder(), "cooldowns.yml");
    }

    static void load() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file());
        ConfigurationSection s = y.getConfigurationSection("cd");
        if (s == null) return;
        long now = System.currentTimeMillis();
        for (String id : s.getKeys(false)) {
            ConfigurationSection sub = s.getConfigurationSection(id);
            if (sub == null) continue;
            for (String key : sub.getKeys(false)) {
                long until = sub.getLong(key);
                if (until > now) MAP.put(id + "|" + key, until);
            }
        }
    }

    static void save() {
        YamlConfiguration y = new YamlConfiguration();
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Long> e : MAP.entrySet()) {
            if (e.getValue() <= now) continue;
            String[] parts = e.getKey().split("\\|", 2);
            if (parts.length == 2) y.set("cd." + parts[0] + "." + parts[1], e.getValue());
        }
        try {
            File f = file();
            File dir = f.getParentFile();
            if (dir != null && !dir.exists() && !dir.mkdirs()) return;
            y.save(f);
        } catch (IOException ex) {
            PowerboundMain.get().getLogger().warning("Could not save cooldowns.yml: " + ex.getMessage());
        }
    }
}
