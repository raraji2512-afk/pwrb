package beta.teneitri.powerboundaddon;

import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Dash, Teleport, Parrot, Slime, Archer, Time. */
final class MobilityPowers implements Listener {
    private static final Sound[] NOISES = {
            Sound.ENTITY_PARROT_IMITATE_CREEPER, Sound.ENTITY_ZOMBIE_AMBIENT, Sound.ENTITY_SKELETON_AMBIENT,
            Sound.ENTITY_SPIDER_AMBIENT, Sound.ENTITY_ENDERMAN_STARE};

    private final JavaPlugin pl;
    private final Map<UUID, Boolean> pullTarget = new HashMap<>();

    MobilityPowers(JavaPlugin pl, Dispatcher d) {
        this.pl = pl;
        d.register("dash", this::dash);
        d.register("teleport", this::teleport);
        d.register("parrot", this::parrot);
        d.register("slime", this::slime);
        d.register("archer", this::archer);
        d.register("time", this::time);
    }

    // ---------------- Dash ----------------
    private void dash(Player p) {
        if (!Cd.ready(p, "dash", "Dash")) return;
        Cd.start(p, "dash", U.n("powers.dash.cooldown-seconds", 8));
        Vector dir = p.getLocation().getDirection().clone();
        dir.setY(Math.max(0.05, dir.getY() * 0.4));
        dir.normalize();
        double speed = U.n("powers.dash.speed", 1.4);
        double dmg = U.n("powers.dash.damage", 4.0);
        U.fx(p, PotionEffectType.RESISTANCE, 20, 0);
        U.snd(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1f, 1.5f);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || t++ >= 5) {
                    cancel();
                    return;
                }
                p.setVelocity(dir.clone().multiply(speed));
                p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 6, 0.2, 0.3, 0.2, 0.02);
                for (Entity e : p.getNearbyEntities(1.4, 1.4, 1.4)) {
                    if (e instanceof LivingEntity le && U.target(p, le)) {
                        le.damage(dmg, p);
                        U.knockAway(p, le, 0.9, 0.35);
                        p.setVelocity(new Vector(0, 0, 0));
                        cancel();
                        return;
                    }
                }
            }
        }.runTaskTimer(pl, 0L, 1L);
    }

    // ---------------- Teleport ----------------
    private void teleport(Player p) {
        if (!Cd.ready(p, "teleport", "Teleport")) return;
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        World w = p.getWorld();
        double range = U.n("powers.teleport.swap-range", 10);

        RayTraceResult er = w.rayTraceEntities(eye, dir, range, 0.4,
                e -> e instanceof LivingEntity && !U.friendly(p, e));
        if (er != null && er.getHitEntity() instanceof LivingEntity le) {
            double d = er.getHitPosition().distance(eye.toVector());
            RayTraceResult br = w.rayTraceBlocks(eye, dir, d, FluidCollisionMode.NEVER, true);
            if (br == null) {
                Location mine = p.getLocation();
                Location theirs = le.getLocation();
                w.spawnParticle(Particle.PORTAL, mine.clone().add(0, 1, 0), 30, 0.3, 0.5, 0.3, 0.5);
                p.teleport(theirs);
                le.teleport(mine);
                if (U.target(p, le)) le.damage(U.n("powers.teleport.swap-damage", 4.0), p);
                U.snd(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
                Cd.start(p, "teleport", U.n("powers.teleport.cooldown-seconds", 12));
                U.msg(p, NamedTextColor.LIGHT_PURPLE, "Swapped places!");
                return;
            }
        }

        // Blink: stop at the first solid block and find a safe landing spot.
        double max = U.n("powers.teleport.blink-distance", 7);
        RayTraceResult rr = w.rayTraceBlocks(eye, dir, max, FluidCollisionMode.NEVER, true);
        double dist = rr == null ? max : Math.max(0.0, rr.getHitPosition().distance(eye.toVector()) - 0.6);
        Location from = p.getLocation();
        for (double d = dist; d >= 1.0; d -= 0.5) {
            Location t = from.clone().add(dir.clone().multiply(d));
            t.setX(Math.floor(t.getX()) + 0.5);
            t.setZ(Math.floor(t.getZ()) + 0.5);
            t.setY(Math.floor(t.getY()));
            if (U.safeStand(t)) {
                w.spawnParticle(Particle.PORTAL, from.clone().add(0, 1, 0), 30, 0.3, 0.5, 0.3, 0.5);
                t.setYaw(from.getYaw());
                t.setPitch(from.getPitch());
                p.teleport(t);
                p.setFallDistance(0f);
                U.snd(t, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
                Cd.start(p, "teleport", U.n("powers.teleport.cooldown-seconds", 12));
                return;
            }
        }
        U.msg(p, NamedTextColor.GRAY, "No safe space to blink to.");
    }

    // ---------------- Parrot ----------------
    private void parrot(Player p) {
        if (!Cd.ready(p, "parrot", "Parrot")) return;
        Cd.start(p, "parrot", U.n("powers.parrot.cooldown-seconds", 12));
        Vector v = p.getVelocity();
        p.setVelocity(new Vector(v.getX(), U.n("powers.parrot.launch", 0.85), v.getZ()));
        U.fx(p, PotionEffectType.SLOW_FALLING, U.ticks("powers.parrot.slow-falling-seconds", 6), 0);
        U.snd(p.getLocation(), NOISES[U.RNG.nextInt(NOISES.length)], 1f, 1f);
        p.getWorld().spawnParticle(Particle.NOTE, p.getLocation().add(0, 2, 0), 8, 0.4, 0.3, 0.4, 1);
        int blind = U.ticks("powers.parrot.blind-seconds", 2);
        for (LivingEntity t : U.targets(p, U.n("powers.parrot.radius", 6))) {
            U.fx(t, PotionEffectType.BLINDNESS, blind, 0);
        }
    }

    // ---------------- Slime ----------------
    private void slime(Player p) {
        if (!Cd.ready(p, "slime", "Slime")) return;
        Cd.start(p, "slime", U.n("powers.slime.cooldown-seconds", 8));
        Vector v = p.getVelocity();
        p.setVelocity(new Vector(v.getX(), U.n("powers.slime.bounce", 1.0), v.getZ()));
        U.snd(p.getLocation(), Sound.ENTITY_SLIME_JUMP, 1f, 0.8f);
        int slow = U.ticks("powers.slime.slow-seconds", 3);
        for (LivingEntity t : U.targets(p, U.n("powers.slime.radius", 6))) {
            U.fx(t, PotionEffectType.SLOWNESS, slow, 1);
        }
    }

    // ---------------- Archer ----------------
    private void archer(Player p) {
        Material m = p.getInventory().getItemInMainHand().getType();
        if (m != Material.BOW && m != Material.CROSSBOW) {
            U.msg(p, NamedTextColor.GRAY, "Hold a bow or crossbow to use the grapple arrow.");
            return;
        }
        if (p.isSneaking()) {
            boolean now = !pullTarget.getOrDefault(p.getUniqueId(), false);
            pullTarget.put(p.getUniqueId(), now);
            U.msg(p, NamedTextColor.AQUA, "Grapple mode: pull " + (now ? "the target to you" : "yourself to the target"));
            return;
        }
        if (!Cd.ready(p, "archer", "Grapple arrow")) return;
        Cd.start(p, "archer", U.n("powers.archer.cooldown-seconds", 7));
        Arrow a = p.launchProjectile(Arrow.class);
        a.setMetadata("pb_grapple", new FixedMetadataValue(pl, true));
        a.setVelocity(p.getLocation().getDirection().multiply(2.5));
        a.setDamage(0.0);
        a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        U.snd(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 0.7f);
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || !U.has(p, "archer")) return;
        if (!(e.getProjectile() instanceof AbstractArrow a)) return;
        a.setVelocity(a.getVelocity().multiply(U.n("powers.archer.arrow-speed-multiplier", 1.15)));
        if (e.getForce() >= 0.99f) {
            a.setDamage(a.getDamage() + U.n("powers.archer.full-draw-bonus-damage", 1.0));
            double ang = Math.toRadians(10);
            Vector v = a.getVelocity();
            double x = v.getX() * Math.cos(ang) - v.getZ() * Math.sin(ang);
            double z = v.getX() * Math.sin(ang) + v.getZ() * Math.cos(ang);
            Arrow extra = p.launchProjectile(Arrow.class, new Vector(x, v.getY(), z));
            extra.setDamage(a.getDamage());
            extra.setCritical(a.isCritical());
            extra.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
        }
    }

    @EventHandler
    public void onGrappleHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Arrow a) || !a.hasMetadata("pb_grapple")) return;
        if (!(a.getShooter() instanceof Player p)) return;
        Location impact;
        if (e.getHitEntity() != null) impact = e.getHitEntity().getLocation();
        else if (e.getHitBlock() != null) impact = e.getHitBlock().getLocation().add(0.5, 1.0, 0.5);
        else impact = a.getLocation();
        boolean pullThem = pullTarget.getOrDefault(p.getUniqueId(), false);
        if (pullThem && e.getHitEntity() instanceof LivingEntity le && U.target(p, le)) {
            Vector v = p.getLocation().toVector().subtract(le.getLocation().toVector());
            if (v.lengthSquared() > 0.01) v.normalize().multiply(1.5);
            v.setY(v.getY() + 0.3);
            le.setVelocity(v);
        } else {
            Vector v = impact.toVector().subtract(p.getLocation().toVector());
            if (v.lengthSquared() > 0.01) v.normalize().multiply(1.7);
            v.setY(v.getY() + 0.3);
            p.setVelocity(v);
            U.fx(p, PotionEffectType.SLOW_FALLING, 100, 0);
        }
        a.remove();
    }

    // ---------------- Time ----------------
    private void time(Player p) {
        if (!Cd.ready(p, "time", "Time")) return;
        Cd.start(p, "time", U.n("powers.time.cooldown-seconds", 30));
        Location anchor = p.getLocation().clone();
        double hp = p.getHealth();
        int delay = U.ticks("powers.time.rewind-seconds", 5);
        U.msg(p, NamedTextColor.GOLD, "Time anchored. Rewinding in " + (delay / 20) + " seconds...");
        U.snd(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!p.isOnline() || p.isDead()) return;
            p.teleport(anchor);
            p.setFallDistance(0f);
            double max = U.maxHealth(p);
            p.setHealth(Math.min(Math.max(hp, 1.0), max));
            U.snd(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 1f);
            U.msg(p, NamedTextColor.GOLD, "You rewound time.");
        }, delay);
    }
}
