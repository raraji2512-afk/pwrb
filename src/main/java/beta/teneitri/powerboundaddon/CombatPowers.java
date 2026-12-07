package beta.teneitri.powerboundaddon;

import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Ragdoll, Tank, Chiwawa, Ace, Witch, Lightning, Shadow, Fade Out. */
final class CombatPowers implements Listener {
    private final JavaPlugin pl;
    private final Map<UUID, Integer> charges = new HashMap<>();
    private final Map<UUID, Long> shadowBroke = new HashMap<>();
    private final Map<UUID, Long> phantom = new HashMap<>();
    private final Set<UUID> phased = ConcurrentHashMap.newKeySet();

    CombatPowers(JavaPlugin pl, Dispatcher d) {
        this.pl = pl;
        d.register("ragdoll", this::ragdoll);
        d.register("tank", this::tank);
        d.register("chiwawa", this::chiwawa);
        d.register("ace", this::ace);
        d.register("witch", this::witch);
        d.register("lighting", this::lightning);   // the main plugin's tag for Lightning is still "lighting"
        d.register("shadow", this::shadow);
        d.register("fade out", this::fadeOut);
    }

    // ---------------- Ragdoll ----------------
    private void ragdoll(Player p) {
        if (!Cd.ready(p, "ragdoll", "Ragdoll")) return;
        Cd.start(p, "ragdoll", U.n("powers.ragdoll.cooldown-seconds", 20));
        int c = charges.getOrDefault(p.getUniqueId(), 0);
        double dmg = U.n("powers.ragdoll.base-damage", 4.0) + c * U.n("powers.ragdoll.damage-per-charge", 2.0);
        double kb = 1.8 + 0.2 * c;
        for (LivingEntity t : U.targets(p, U.n("powers.ragdoll.radius", 6))) {
            t.damage(dmg, p);
            U.knockAway(p, t, kb, 0.5);
        }
        charges.remove(p.getUniqueId());
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 0.5, 0), 40, 2, 0.3, 2, 0.05);
        U.snd(p.getLocation(), Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1f, 0.8f);
        U.msg(p, NamedTextColor.GOLD, "Shockwave with " + c + " stored charges!");
    }

    // ---------------- Tank ----------------
    private void tank(Player p) {
        if (!Cd.ready(p, "tank", "Tank")) return;
        Cd.start(p, "tank", U.n("powers.tank.cooldown-seconds", 20));
        double dmg = U.n("powers.tank.damage", 6.0);
        for (LivingEntity t : U.targets(p, U.n("powers.tank.radius", 6))) {
            t.damage(dmg, p);
            U.knockAway(p, t, 1.5, 0.4);
        }
        U.fx(p, PotionEffectType.ABSORPTION, 160, 1);
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 0.5, 0), 40, 2, 0.3, 2, 0.05);
        U.snd(p.getLocation(), Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1f, 0.6f);
    }

    // ---------------- Chiwawa ----------------
    private void chiwawa(Player p) {
        if (!Cd.ready(p, "chiwawa", "Chiwawa")) return;
        Cd.start(p, "chiwawa", U.n("powers.chiwawa.cooldown-seconds", 12));
        Vector dir = p.getLocation().getDirection().clone().normalize().multiply(1.5);
        dir.setY(0.3);
        p.setVelocity(dir);
        U.snd(p.getLocation(), Sound.ENTITY_WOLF_GROWL, 1f, 1.6f);
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!p.isOnline() || p.isDead()) return;
            Player t = U.nearestEnemyPlayer(p, 3.0);
            if (t == null) return;
            t.damage(U.n("powers.chiwawa.bite-damage", 4.0), p);
            U.fx(t, PotionEffectType.WEAKNESS, 80, 0);
            U.fx(p, PotionEffectType.SPEED, 120, 1);
            U.fx(p, PotionEffectType.HASTE, 120, 0);
            U.snd(t.getLocation(), Sound.ENTITY_PHANTOM_BITE, 1f, 1.5f);
            U.msg(t, NamedTextColor.RED, "You were bitten!");
        }, 4L);
    }

    // ---------------- Ace ----------------
    private void ace(Player p) {
        if (!Cd.ready(p, "ace", "Ace")) return;
        Player t = U.nearestEnemyPlayer(p, U.n("powers.ace.radius", 5));
        if (t == null) {
            U.msg(p, NamedTextColor.GRAY, "No enemy within range.");
            return;
        }
        Cd.start(p, "ace", U.n("powers.ace.cooldown-seconds", 45));
        DamageSource src = DamageSource.builder(DamageType.INDIRECT_MAGIC)
                .withCausingEntity(p).withDirectEntity(p).build();
        t.damage(U.n("powers.ace.damage", 20.0), src);
        double self = U.n("powers.ace.self-damage", 6.0);
        p.setHealth(Math.max(1.0, p.getHealth() - self));
        p.getWorld().spawnParticle(Particle.CRIT, t.getLocation().add(0, 1, 0), 40, 0.4, 0.6, 0.4, 0.3);
        U.snd(t.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 0.6f);
        U.msg(p, NamedTextColor.GOLD, "All in! The house takes a cut.");
        U.msg(t, NamedTextColor.DARK_RED, "An ace hits you!");
    }

    // ---------------- Witch ----------------
    private void witch(Player p) {
        if (!Cd.ready(p, "witch", "Witch")) return;
        Player t = U.nearestEnemyPlayer(p, U.n("powers.witch.radius", 10));
        if (t == null) {
            U.msg(p, NamedTextColor.GRAY, "No enemy within range.");
            return;
        }
        Cd.start(p, "witch", U.n("powers.witch.cooldown-seconds", 25));
        U.fx(t, PotionEffectType.POISON, 100, 1);
        PotionEffectType[] extra = {PotionEffectType.WEAKNESS, PotionEffectType.SLOWNESS, PotionEffectType.MINING_FATIGUE};
        int[] amp = {0, 3, 0};
        int i = U.RNG.nextInt(extra.length);
        U.fx(t, extra[i], 100, amp[i]);
        U.fx(p, PotionEffectType.REGENERATION, 100, 0);
        U.snd(t.getLocation(), Sound.ENTITY_WITCH_CELEBRATE, 1f, 1f);
        U.msg(t, NamedTextColor.DARK_GREEN, "You were hexed!");
    }

    // ---------------- Lightning ----------------
    private void lightning(Player p) {
        if (!Cd.ready(p, "lightning", "Lightning")) return;
        boolean mobs = U.b("powers.lightning.hit-mobs", false);
        List<LivingEntity> victims = new ArrayList<>();
        for (LivingEntity le : U.targets(p, U.n("powers.lightning.radius", 25))) {
            if (mobs || le instanceof Player) victims.add(le);
        }
        if (victims.isEmpty()) {
            U.msg(p, NamedTextColor.GRAY, "No enemies in range.");
            return;
        }
        Cd.start(p, "lightning", U.n("powers.lightning.cooldown-seconds", 45));
        int strikes = (int) U.n("powers.lightning.strikes", 5);
        double dmg = U.n("powers.lightning.damage-per-strike", 3.0);
        U.snd(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 1f);
        for (LivingEntity t : victims) {
            new BukkitRunnable() {
                int i = 0;

                @Override
                public void run() {
                    if (i++ >= strikes || !t.isValid() || t.isDead()) {
                        cancel();
                        return;
                    }
                    t.getWorld().strikeLightningEffect(t.getLocation());
                    t.damage(dmg, p);
                }
            }.runTaskTimer(pl, 0L, 10L);
        }
        U.msg(p, NamedTextColor.YELLOW, "Thunder answers your call! (" + victims.size() + " targets)");
    }

    // ---------------- Shadow ----------------
    private void shadow(Player p) {
        if (!Cd.ready(p, "shadow", "Shadow")) return;
        Cd.start(p, "shadow", U.n("powers.shadow.cooldown-seconds", 30));
        U.fxQuiet(p, PotionEffectType.INVISIBILITY, 200, 0);
        U.fx(p, PotionEffectType.SPEED, 200, 1);
        ArmorHider.hide(p, 200);
        p.getWorld().spawnParticle(Particle.SQUID_INK, p.getLocation().add(0, 1, 0), 25, 0.3, 0.6, 0.3, 0.02);
        U.snd(p.getLocation(), Sound.ENTITY_BAT_DEATH, 1f, 0.6f);
        U.msg(p, NamedTextColor.DARK_GRAY, "You melt into the shadows. Your first hit is a backstab.");
    }

    // ---------------- Fade Out ----------------
    private void fadeOut(Player p) {
        if (!Cd.ready(p, "fadeout", "Fade Out")) return;
        Cd.start(p, "fadeout", U.n("powers.fadeout.cooldown-seconds", 45));
        UUID id = p.getUniqueId();
        int inv = U.ticks("powers.fadeout.invulnerable-seconds", 2.5);
        phased.add(id);
        U.fxQuiet(p, PotionEffectType.INVISIBILITY, 80, 0);
        U.fx(p, PotionEffectType.SPEED, 80, 1);
        ArmorHider.hide(p, 80);
        U.snd(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
        U.msg(p, NamedTextColor.GRAY, "You fade out. Nothing can touch you for a moment.");
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            phased.remove(id);
            if (p.isOnline()) U.msg(p, NamedTextColor.GRAY, "You are solid again.");
        }, inv);
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            phased.remove(id);
            phantom.put(id, System.currentTimeMillis() + 10_000L);
            if (p.isOnline()) U.msg(p, NamedTextColor.GRAY, "Your next hit is a phantom strike!");
        }, 80L);
    }

    // ---------------- hooks ----------------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAnyDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && phased.contains(p.getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        long now = System.currentTimeMillis();

        // Ragdoll: store a charge and damp knockback.
        if (e.getEntity() instanceof Player v && U.has(v, "ragdoll")) {
            charges.merge(v.getUniqueId(), 1, (a, b) -> Math.min(5, a + b));
            Bukkit.getScheduler().runTaskLater(pl, () -> {
                Vector vel = v.getVelocity();
                v.setVelocity(new Vector(vel.getX() * 0.2, vel.getY(), vel.getZ() * 0.2));
            }, 1L);
            v.sendActionBar(Component.text("Charges: " + charges.getOrDefault(v.getUniqueId(), 0) + "/5", NamedTextColor.GOLD));
        }

        if (!(e.getDamager() instanceof Player a)) return;

        // Shadow backstab.
        if (U.has(a, "shadow") && a.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            e.setDamage(e.getDamage() + U.n("powers.shadow.backstab-damage", 4.0));
            a.removePotionEffect(PotionEffectType.INVISIBILITY);
            ArmorHider.show(a);
            shadowBroke.put(a.getUniqueId(), now);
            U.msg(a, NamedTextColor.DARK_GRAY, "Backstab!");
        }

        // Fade Out phantom strike.
        Long ph = phantom.get(a.getUniqueId());
        if (ph != null) {
            if (ph > now) {
                e.setDamage(e.getDamage() + U.n("powers.fadeout.phantom-strike-damage", 3.0));
                phantom.remove(a.getUniqueId());
                U.msg(a, NamedTextColor.GRAY, "Phantom strike!");
            } else {
                phantom.remove(a.getUniqueId());
            }
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        Player k = e.getEntity().getKiller();
        if (k == null || !U.has(k, "shadow")) return;
        Long t = shadowBroke.get(k.getUniqueId());
        if (t != null && System.currentTimeMillis() - t < 2000L) {
            Cd.reduce(k, "shadow", 10_000L);
            U.msg(k, NamedTextColor.DARK_GRAY, "The kill refunds 10 seconds of cooldown.");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        charges.remove(id);
        shadowBroke.remove(id);
        phantom.remove(id);
        phased.remove(id);
        ArmorHider.show(e.getPlayer());
    }
}
