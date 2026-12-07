package beta.teneitri.powerboundaddon;

import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Runs twice a second: passive effects, attribute modifiers and vampire bookkeeping. */
final class Ticker implements Runnable {
    private final JavaPlugin pl;
    private final Map<UUID, String> last = new HashMap<>();

    Ticker(JavaPlugin pl) {
        this.pl = pl;
    }

    @Override
    public void run() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            try {
                tick(p);
            } catch (Throwable t) {
                pl.getLogger().warning("Passive tick failed for " + p.getName() + ": " + t);
            }
        }
        last.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    private void tick(Player p) {
        String cur = U.currentPower(p);
        String prev = last.put(p.getUniqueId(), cur);
        if ("vampire".equals(prev) && !"vampire".equals(cur)) vampireReset(p);

        String cat = Categories.of(p);
        U.mod(p, "max_health", "tank_hp", 4.0, AttributeModifier.Operation.ADD_NUMBER, cur.equals("tank"));
        U.mod(p, "knockback_resistance", "chiwawa_kb", 0.25, AttributeModifier.Operation.ADD_NUMBER, cur.equals("chiwawa"));
        U.mod(p, "knockback_resistance", "bruiser_kb", 0.25, AttributeModifier.Operation.ADD_NUMBER, "bruiser".equals(cat));

        switch (cur) {
            case "miner" -> {
                U.keep(p, PotionEffectType.HASTE, 2, 100);
                if (p.getLocation().getY() < 0) {
                    U.keep(p, PotionEffectType.NIGHT_VISION, 0, 260);
                    U.keep(p, PotionEffectType.STRENGTH, 0, 100);
                }
            }
            case "slime" -> U.keep(p, PotionEffectType.JUMP_BOOST, 1, 100);
            case "light" -> U.keep(p, PotionEffectType.SPEED, 0, 100);
            case "tank" -> {
                if (p.isSneaking()) U.keep(p, PotionEffectType.RESISTANCE, 0, 60);
            }
            case "poseidon" -> {
                if (p.isInWater()) U.keep(p, PotionEffectType.CONDUIT_POWER, 0, 100);
            }
            case "vampire" -> {
                PotionEffect sp = p.getPotionEffect(PotionEffectType.SPEED);
                if (sp == null || sp.getAmplifier() < 1) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 1, false, false, true));
                }
                AttributeInstance mh = U.inst(p, "max_health");
                double cap = U.n("vampire.max-hearts", 25) * 2.0;
                if (mh != null && mh.getBaseValue() > cap) {
                    mh.setBaseValue(cap);
                    if (p.getHealth() > cap) p.setHealth(cap);
                }
            }
            default -> {
            }
        }
    }

    /** A vampire who changes power loses every stolen heart (a Dragon Egg bonus is kept). */
    private void vampireReset(Player p) {
        AttributeInstance mh = U.inst(p, "max_health");
        if (mh != null) {
            mh.setBaseValue(20.0 + Old.eggBonus(p.getUniqueId()));
            double max = U.maxHealth(p);
            if (p.getHealth() > max) p.setHealth(max);
        }
        PotionEffect sp = p.getPotionEffect(PotionEffectType.SPEED);
        if (sp != null && sp.isInfinite()) p.removePotionEffect(PotionEffectType.SPEED);
        U.msg(p, NamedTextColor.GRAY, "You are no longer a vampire - the hearts you stole fade away.");
    }
}
