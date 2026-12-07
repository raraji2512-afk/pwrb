package beta.teneitri.powerboundaddon;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Power categories and their descriptions. Lists live in config.yml. */
final class Categories {
    private static final Map<String, String> CAT = new HashMap<>();
    private static final Set<EntityType> PEACEFUL_MOBS = EnumSet.noneOf(EntityType.class);
    private static boolean enabled = true;

    static final Map<String, String> PASSIVES = Map.of(
            "undead", "Hostile mobs ignore you unless you hit them first (bosses and Wardens excluded).",
            "peaceful", "Iron golems, bees, polar bears, piglins and other neutral mobs leave you alone, and villagers give you a trade discount.",
            "arcane", "You take 20% less damage from magic, poison and wither.",
            "swift", "You take half fall damage, and sprinting does not drain hunger.",
            "bruiser", "You have 25% knockback resistance.",
            "elemental", "You are immune to your own element: freezing, fire, drowning or lightning.");

    private Categories() {}

    static void load(FileConfiguration cfg) {
        CAT.clear();
        PEACEFUL_MOBS.clear();
        enabled = cfg.getBoolean("categories.enabled", true);
        ConfigurationSection s = cfg.getConfigurationSection("categories");
        if (s != null) {
            for (String key : s.getKeys(false)) {
                if (!s.isList(key) || key.equals("peaceful-neutral-mobs")) continue;
                for (String power : s.getStringList(key)) CAT.put(power, key.toLowerCase(Locale.ROOT));
            }
            for (String name : s.getStringList("peaceful-neutral-mobs")) {
                try {
                    PEACEFUL_MOBS.add(EntityType.valueOf(name.toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException ignored) {
                    // unknown on this server version
                }
            }
        }
    }

    static boolean enabled() {
        return enabled;
    }

    static boolean isNeutralMob(EntityType t) {
        return PEACEFUL_MOBS.contains(t);
    }

    /** The player's category, or null if none (or categories are disabled). */
    static String of(Player p) {
        if (!enabled) return null;
        for (String t : p.getScoreboardTags()) {
            String c = CAT.get(t);
            if (c != null) return c;
        }
        return null;
    }
}
