package beta.teneitri.powerboundaddon;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Reflection bridge to the original Powerbound SMP plugin. */
final class Old {
    static final String NAME = "powerboundSMP";
    private static final String PKG = "beta.teneitri.powerboundSMP.";

    private static Method reductionMethod;
    private static boolean reductionTried;
    private static Field eggBonusField;
    private static boolean eggTried;

    /** One-line /powerinfo texts for the reworked powers. */
    static final Map<String, String> INFO = new LinkedHashMap<>();

    static {
        INFO.put("dash", "F: dash about 7 blocks; the first enemy you hit takes 2 hearts and is knocked back. Brief Resistance while dashing.");
        INFO.put("teleport", "F: swap places with the enemy you look at (they take 2 hearts) or blink forward without passing through walls.");
        INFO.put("parrot", "No fall damage. F: hop up with Slow Falling and blind nearby enemies for 2s.");
        INFO.put("slime", "Jump Boost and no fall damage; hard landings slow enemies. F: big bounce that slows nearby enemies.");
        INFO.put("archer", "Faster arrows, extra damage and a second arrow on full draw. F with a bow: grapple arrow (Shift+F switches pull-self / pull-target).");
        INFO.put("time", "F: anchor your position and health, rewind to them after 5 seconds.");
        INFO.put("frost", "Frost Walker. F: nearby enemies are slowed and frozen for 3s and take extra damage from you.");
        INFO.put("gravity", "No fall damage. F: push enemies away (Shift+F pulls them in); they levitate and take cactus damage.");
        INFO.put("brewery", "F: enemies within 7 blocks are rooted and weakened; you gain Strength while they are rooted.");
        INFO.put("lock pot", "F: lock a player you look at - no moving, potions, pearls, chorus, elytra or sprinting - and they take extra damage from you.");
        INFO.put("dreamer", "Immune to magma and cactus. F: nearest enemy is slowed, darkened and cannot sprint while you turn invisible.");
        INFO.put("light", "Speed and Glowing immunity. F: flash that blinds enemies, reveals invisible ones and heals teammates.");
        INFO.put("telepathy", "F: open the inventory of the player you look at for 4s and see invisible players for 60s.");
        INFO.put("beautiful stranger", "Less damage from arrows. F: charm the nearest enemy - they spin, slow down, cannot hit you and you take their held item.");
        INFO.put("ragdoll", "Much less knockback; every hit you take stores a charge. F: shockwave that deals damage scaled by your charges.");
        INFO.put("tank", "+2 hearts, Resistance while sneaking. F: damaging shockwave and Absorption.");
        INFO.put("chiwawa", "Knockback resistance. F: lunge and bite for 2 hearts plus Weakness, then Speed and Haste.");
        INFO.put("ace", "Speed and Resistance when hurt badly. F: 10 hearts of armour-ignoring damage to the nearest enemy; you take 3 hearts back.");
        INFO.put("witch", "Less magic damage. F: Poison plus a random debuff on the nearest enemy; you regenerate.");
        INFO.put("lighting", "F: enemies within 25 blocks are hit by a barrage of lightning.");
        INFO.put("shadow", "F: invisible (armour hidden) with Speed II; your first hit is a backstab, and a kill refunds cooldown.");
        INFO.put("fade out", "F: 2.5s of invulnerability, 4s of invisibility with hidden armour; your next hit afterwards deals extra damage.");
        INFO.put("miner", "Haste III (plus Night Vision and Strength below Y=0). 50% of ores smelt instantly, bonus drops. F: ore pulse.");
        INFO.put("void", "Pickaxe breaks bedrock (not at world limits). F: nearby enemies are blinded, withered and dropped 4 blocks.");
        INFO.put("vampire", "Speed II; double melee damage at night, burns in daylight. F: bite to gain a heart (max 25 hearts). Lose it all if you change power.");
    }

    private Old() {}

    static JavaPlugin plugin() {
        return PowerboundMain.get();
    }

    private static Class<?> cls(String simple) throws ClassNotFoundException {
        ClassLoader cl = Old.class.getClassLoader();
        return Class.forName(PKG + simple, true, cl);
    }

    /** Shard-upgrade cooldown reduction as a fraction (0.0 - 0.9). */
    static double reduction(Player p) {
        try {
            if (!reductionTried) {
                reductionTried = true;
                reductionMethod = cls("CooldownBonus").getDeclaredMethod("reductionFor", Player.class);
                reductionMethod.setAccessible(true);
            }
            if (reductionMethod == null) return 0.0;
            Object r = reductionMethod.invoke(null, p);
            if (r instanceof Double d) return Math.max(0.0, Math.min(0.9, d));
        } catch (Throwable t) {
            reductionMethod = null;
        }
        return 0.0;
    }

    /** Max-health bonus a Dragon Egg carrier currently has from the main plugin. */
    static double eggBonus(UUID id) {
        try {
            if (!eggTried) {
                eggTried = true;
                eggBonusField = cls("DragonEggPerks").getDeclaredField("BONUS");
                eggBonusField.setAccessible(true);
            }
            if (eggBonusField == null) return 0.0;
            Object m = eggBonusField.get(null);
            if (m instanceof Map<?, ?> map) {
                Object v = map.get(id);
                if (v instanceof Number num) return num.doubleValue();
            }
        } catch (Throwable t) {
            eggBonusField = null;
        }
        return 0.0;
    }

    /** Pushes this add-on's overrides into the main plugin's in-memory config. */
    static void applyOverrides() {
        JavaPlugin op = plugin();
        if (op == null) return;
        FileConfiguration c = op.getConfig();
        FileConfiguration mine = Addon.cfg();

        double w = mine.getDouble("overrides.wardens-echo-cooldown-seconds", -1);
        if (w > 0) {
            c.set("wardens-echo.cooldown-seconds", w);
            c.set("power-info.wardens_echo", "F fires the Warden's sonic boom: 5 hearts through armour, " + (int) w + " second cooldown.");
        }
        double po = mine.getDouble("overrides.poseidon-rain-cooldown-seconds", -1);
        if (po > 0) c.set("cooldowns.poseidon-seconds", po);

        for (Map.Entry<String, String> e : INFO.entrySet()) {
            c.set("power-info." + e.getKey(), e.getValue());
            c.set("power-info." + e.getKey().replace(' ', '_'), e.getValue());
        }
        String cat = "Category: see /powercategory.";
        c.set("power-info.category", cat);
    }
}
