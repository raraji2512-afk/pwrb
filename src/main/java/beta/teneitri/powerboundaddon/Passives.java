package beta.teneitri.powerboundaddon;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Warden;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Category passives, plus the always-on damage rules of individual powers. */
final class Passives implements Listener {
    private final JavaPlugin pl;
    private final Map<String, Long> provoked = new ConcurrentHashMap<>();

    Passives(JavaPlugin pl) {
        this.pl = pl;
    }

    private static String key(UUID mob, UUID player) {
        return mob + ":" + player;
    }

    private boolean isProvoked(Entity mob, Player p) {
        Long until = provoked.get(key(mob.getUniqueId(), p.getUniqueId()));
        if (until == null) return false;
        if (until < System.currentTimeMillis()) {
            provoked.remove(key(mob.getUniqueId(), p.getUniqueId()));
            return false;
        }
        return true;
    }

    // ---------------- incoming damage ----------------
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        EntityDamageEvent.DamageCause c = e.getCause();
        String cat = Categories.of(p);

        if (c == EntityDamageEvent.DamageCause.FALL) {
            if (U.has(p, "parrot") || U.has(p, "gravity")) {
                e.setCancelled(true);
                return;
            }
            if (U.has(p, "slime")) {
                if (p.getFallDistance() >= 4) {
                    for (org.bukkit.entity.LivingEntity t : U.targets(p, 4.0)) {
                        U.fx(t, PotionEffectType.SLOWNESS, 40, 0);
                    }
                }
                e.setCancelled(true);
                return;
            }
            if ("swift".equals(cat)) e.setDamage(e.getDamage() * 0.5);
        }

        if (U.has(p, "dreamer")
                && (c == EntityDamageEvent.DamageCause.HOT_FLOOR || c == EntityDamageEvent.DamageCause.CONTACT)) {
            e.setCancelled(true);
            return;
        }

        if (c == EntityDamageEvent.DamageCause.MAGIC || c == EntityDamageEvent.DamageCause.POISON
                || c == EntityDamageEvent.DamageCause.WITHER) {
            double f = U.has(p, "witch") ? 0.65 : ("arcane".equals(cat) ? 0.8 : 1.0);
            if (f != 1.0) e.setDamage(e.getDamage() * f);
        }

        if ("elemental".equals(cat)) {
            boolean immune = (U.has(p, "frost") && c == EntityDamageEvent.DamageCause.FREEZE)
                    || (U.has(p, "phoenix") && (c == EntityDamageEvent.DamageCause.FIRE
                    || c == EntityDamageEvent.DamageCause.FIRE_TICK || c == EntityDamageEvent.DamageCause.LAVA))
                    || (U.has(p, "poseidon") && c == EntityDamageEvent.DamageCause.DROWNING)
                    || (U.has(p, "lighting") && c == EntityDamageEvent.DamageCause.LIGHTNING);
            if (immune) {
                if (U.has(p, "phoenix")) p.setFireTicks(0);
                e.setCancelled(true);
                return;
            }
        }

        if (U.has(p, "ace")) {
            double after = p.getHealth() - e.getFinalDamage();
            if (after > 0 && after <= 6.0) {
                if (!p.hasPotionEffect(PotionEffectType.SPEED)) U.fx(p, PotionEffectType.SPEED, 160, 1);
                if (!p.hasPotionEffect(PotionEffectType.RESISTANCE)) U.fx(p, PotionEffectType.RESISTANCE, 160, 1);
            }
        }
    }

    // ---------------- remember who provoked which mob ----------------
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProvoke(EntityDamageByEntityEvent e) {
        Player p = null;
        if (e.getDamager() instanceof Player dp) p = dp;
        else if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player sp) p = sp;
        if (p == null || e.getEntity() instanceof Player) return;
        long until = System.currentTimeMillis() + (long) (U.n("categories.provoke-seconds", 30) * 1000L);
        provoked.put(key(e.getEntity().getUniqueId(), p.getUniqueId()), until);
    }

    // ---------------- mob targeting ----------------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent e) {
        if (!(e.getTarget() instanceof Player p)) return;
        String cat = Categories.of(p);
        if (cat == null) return;
        Entity mob = e.getEntity();
        if ("undead".equals(cat)) {
            if (mob instanceof Enemy && !(mob instanceof Warden) && !(mob instanceof Boss) && !isProvoked(mob, p)) {
                e.setCancelled(true);
            }
        } else if ("peaceful".equals(cat)) {
            if (Categories.isNeutralMob(mob.getType()) && !isProvoked(mob, p)) e.setCancelled(true);
        }
    }

    // ---------------- hunger ----------------
    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && "swift".equals(Categories.of(p))
                && p.isSprinting() && e.getFoodLevel() < p.getFoodLevel()) {
            e.setCancelled(true);
        }
    }

    // ---------------- villagers ----------------
    @EventHandler(ignoreCancelled = true)
    public void onVillager(PlayerInteractEntityEvent e) {
        if (e.getRightClicked() instanceof AbstractVillager && "peaceful".equals(Categories.of(e.getPlayer()))) {
            U.keep(e.getPlayer(), PotionEffectType.HERO_OF_THE_VILLAGE, 0, 400);
        }
    }
}
