package beta.teneitri.powerboundaddon;

import org.bukkit.plugin.java.JavaPlugin;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Frost, Gravity, Brewery, Lock Pot, Dreamer, Light, Telepathy, Beautiful Stranger. */
final class ControlPowers implements Listener {
    private record Lock(UUID caster, long until) {}

    private final JavaPlugin pl;
    private final Map<UUID, Long> rooted = new HashMap<>();
    private final Map<UUID, Long> noSprint = new HashMap<>();
    private final Map<UUID, Lock> locked = new HashMap<>();
    private final Map<UUID, Lock> frozen = new HashMap<>();
    private final Map<UUID, Lock> charmed = new HashMap<>();
    private final Map<UUID, Long> telepathy = new ConcurrentHashMap<>();

    ControlPowers(JavaPlugin pl, Dispatcher d) {
        this.pl = pl;
        d.register("frost", this::frost);
        d.register("gravity", this::gravity);
        d.register("brewery", this::brewery);
        d.register("lock pot", this::lockPot);
        d.register("dreamer", this::dreamer);
        d.register("light", this::light);
        d.register("telepathy", this::telepathy);
        d.register("beautiful stranger", this::stranger);
    }

    private static long now() {
        return System.currentTimeMillis();
    }

    private boolean isLocked(UUID id) {
        Lock l = locked.get(id);
        if (l == null) return false;
        if (l.until() <= now()) {
            locked.remove(id);
            return false;
        }
        return true;
    }

    // ---------------- Frost ----------------
    private void frost(Player p) {
        if (!Cd.ready(p, "frost", "Frost")) return;
        double r = U.n("powers.frost.radius", 8);
        int dur = U.ticks("powers.frost.duration-seconds", 3);
        long until = now() + dur * 50L;
        int hit = 0;
        for (LivingEntity t : U.targets(p, r)) {
            U.fx(t, PotionEffectType.SLOWNESS, dur, 3);
            t.setFreezeTicks(Math.min(t.getMaxFreezeTicks(), dur + 40));
            frozen.put(t.getUniqueId(), new Lock(p.getUniqueId(), until));
            t.getWorld().spawnParticle(Particle.SNOWFLAKE, t.getLocation().add(0, 1, 0), 25, 0.4, 0.6, 0.4, 0.02);
            if (t instanceof Player tp) U.msg(tp, NamedTextColor.AQUA, "You have been frozen!");
            hit++;
        }
        Cd.start(p, "frost", U.n("powers.frost.cooldown-seconds", 35));
        U.snd(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 60, r / 3, 0.5, r / 3, 0.05);
        U.msg(p, NamedTextColor.AQUA, "Froze " + hit + " enemies.");
    }

    private void walker(Player p, Location to) {
        Block base = to.getBlock().getRelative(0, -1, 0);
        int r = (int) U.n("powers.frost.walker-radius", 2);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r + 1) continue;
                Block b = base.getRelative(dx, 0, dz);
                if (b.getType() == Material.WATER && b.getBlockData() instanceof Levelled lv && lv.getLevel() == 0
                        && b.getRelative(0, 1, 0).getType().isAir()) {
                    b.setType(Material.FROSTED_ICE, false);
                }
            }
        }
    }

    // ---------------- Gravity ----------------
    private void gravity(Player p) {
        if (!Cd.ready(p, "gravity", "Gravity")) return;
        Cd.start(p, "gravity", U.n("powers.gravity.cooldown-seconds", 15));
        boolean pull = p.isSneaking();
        double r = U.n("powers.gravity.radius", 8);
        U.snd(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1f, 0.5f);
        for (LivingEntity t : U.targets(p, r)) {
            Vector v = pull
                    ? p.getLocation().toVector().subtract(t.getLocation().toVector())
                    : t.getLocation().toVector().subtract(p.getLocation().toVector());
            v.setY(0);
            if (v.lengthSquared() < 0.0001) v = new Vector(0, 0, 0);
            else v.normalize().multiply(pull ? 1.0 : 1.2);
            v.setY(0.3);
            t.setVelocity(v);
            U.fx(t, PotionEffectType.LEVITATION, 40, 0);
            U.fx(t, PotionEffectType.SLOW_FALLING, 100, 0);
            new BukkitRunnable() {
                int i = 0;

                @Override
                public void run() {
                    if (!t.isValid() || t.isDead() || i++ >= 4) {
                        cancel();
                        return;
                    }
                    t.damage(1.0, DamageSource.builder(DamageType.CACTUS).build());
                }
            }.runTaskTimer(pl, 10L, 10L);
        }
    }

    // ---------------- Brewery ----------------
    private void brewery(Player p) {
        if (!Cd.ready(p, "brewery", "Brewery")) return;
        Cd.start(p, "brewery", U.n("powers.brewery.cooldown-seconds", 25));
        double r = U.n("powers.brewery.radius", 7);
        int rootTicks = (int) Math.round(U.n("powers.brewery.root-seconds", 2.5) * 20);
        int hit = 0;
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (e instanceof Player t && U.target(p, t) && p.getLocation().distanceSquared(t.getLocation()) <= r * r) {
                rooted.put(t.getUniqueId(), now() + rootTicks * 50L);
                U.fx(t, PotionEffectType.WEAKNESS, 100, 0);
                U.msg(t, NamedTextColor.DARK_PURPLE, "You are rooted in place!");
                hit++;
            }
        }
        if (hit > 0) U.fx(p, PotionEffectType.STRENGTH, rootTicks, 0);
        for (int i = 0; i < 36; i++) {
            double a = Math.toRadians(i * 10);
            Location l = p.getLocation().add(Math.cos(a) * r, 0.2, Math.sin(a) * r);
            p.getWorld().spawnParticle(Particle.WITCH, l, 2, 0.1, 0.1, 0.1, 0);
        }
        U.snd(p.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, 1f, 0.7f);
    }

    // ---------------- Lock Pot ----------------
    private void lockPot(Player p) {
        if (!Cd.ready(p, "lockpot", "Lock Pot")) return;
        Entity te = p.getTargetEntity((int) U.n("powers.lockpot.range", 15));
        if (!(te instanceof Player t) || !U.target(p, t)) {
            U.msg(p, NamedTextColor.GRAY, "Look at an enemy player.");
            return;
        }
        Cd.start(p, "lockpot", U.n("powers.lockpot.cooldown-seconds", 20));
        int dur = U.ticks("powers.lockpot.lock-seconds", 6);
        locked.put(t.getUniqueId(), new Lock(p.getUniqueId(), now() + dur * 50L));
        U.fx(t, PotionEffectType.GLOWING, dur, 0);
        t.setSprinting(false);
        if (t.isGliding()) t.setGliding(false);
        U.msg(t, NamedTextColor.DARK_RED, "You are locked down!");
        U.msg(p, NamedTextColor.GREEN, "Locked " + t.getName() + " for " + (dur / 20) + "s.");
        U.snd(t.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.5f);
    }

    // ---------------- Dreamer ----------------
    private void dreamer(Player p) {
        if (!Cd.ready(p, "dreamer", "Dreamer")) return;
        Player t = U.nearestEnemyPlayer(p, U.n("powers.dreamer.radius", 8));
        if (t == null) {
            U.msg(p, NamedTextColor.GRAY, "Nobody close enough to dream at.");
            return;
        }
        Cd.start(p, "dreamer", U.n("powers.dreamer.cooldown-seconds", 30));
        int dur = U.ticks("powers.dreamer.seconds", 5);
        U.fx(t, PotionEffectType.SLOWNESS, dur, 3);
        U.fx(t, PotionEffectType.DARKNESS, dur, 0);
        noSprint.put(t.getUniqueId(), now() + dur * 50L);
        t.setSprinting(false);
        U.fxQuiet(p, PotionEffectType.INVISIBILITY, dur, 0);
        U.msg(t, NamedTextColor.DARK_PURPLE, "You are caught in a nightmare...");
        new BukkitRunnable() {
            int i = 0;

            @Override
            public void run() {
                if (!t.isOnline() || t.isDead() || i++ >= dur / 10) {
                    cancel();
                    return;
                }
                t.playHurtAnimation(0f);
            }
        }.runTaskTimer(pl, 0L, 10L);
    }

    // ---------------- Light ----------------
    private void light(Player p) {
        if (!Cd.ready(p, "light", "Light")) return;
        Cd.start(p, "light", U.n("powers.light.cooldown-seconds", 20));
        double r = U.n("powers.light.radius", 8);
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (!(e instanceof LivingEntity le)) continue;
            if (U.target(p, e)) {
                U.fx(le, PotionEffectType.BLINDNESS, 60, 0);
                if (le.hasPotionEffect(PotionEffectType.INVISIBILITY)) U.fx(le, PotionEffectType.GLOWING, 160, 0);
            } else if (e instanceof Player ally && U.sameTeam(p, ally)) {
                U.fx(ally, PotionEffectType.REGENERATION, 100, 0);
            }
        }
        U.fx(p, PotionEffectType.REGENERATION, 60, 1);
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 60, r / 4, 0.8, r / 4, 0.05);
        U.snd(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1f, 1.5f);
    }

    // ---------------- Telepathy ----------------
    private void telepathy(Player p) {
        if (!Cd.ready(p, "telepathy", "Telepathy")) return;
        Entity te = p.getTargetEntity(15);
        if (!(te instanceof Player t)) {
            U.msg(p, NamedTextColor.GRAY, "Look at a player within 15 blocks.");
            return;
        }
        if (U.b("powers.telepathy.skip-teammates", true) && U.sameTeam(p, t)) {
            U.msg(p, NamedTextColor.GRAY, "You can't read a teammate's mind.");
            return;
        }
        Cd.start(p, "telepathy", U.n("powers.telepathy.cooldown-seconds", 600));
        p.openInventory(t.getInventory());
        telepathy.put(p.getUniqueId(), now() + 4000L);
        U.msg(p, NamedTextColor.LIGHT_PURPLE, "You see into " + t.getName() + "'s mind for 4 seconds.");
        U.snd(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 1f);
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            telepathy.remove(p.getUniqueId());
            if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() != null
                    && t.equals(p.getOpenInventory().getTopInventory().getHolder())) {
                p.closeInventory();
            }
        }, 80L);
        reveal(p, 1200);
    }

    private void reveal(Player p, int ticks) {
        U.msg(p, NamedTextColor.LIGHT_PURPLE, "You can now see invisible players for 60 seconds.");
        new BukkitRunnable() {
            int left = ticks;

            @Override
            public void run() {
                if (!p.isOnline() || left <= 0) {
                    cancel();
                    return;
                }
                left -= 5;
                for (Player o : p.getWorld().getPlayers()) {
                    if (o.equals(p) || !o.hasPotionEffect(PotionEffectType.INVISIBILITY)) continue;
                    if (o.getLocation().distanceSquared(p.getLocation()) > 64 * 64) continue;
                    for (double y = 0.2; y < 2.0; y += 0.5) {
                        p.spawnParticle(Particle.DUST, o.getLocation().add(0, y, 0), 2, 0.2, 0.1, 0.2, 0,
                                new Particle.DustOptions(Color.fromRGB(190, 120, 255), 1.3f));
                    }
                }
            }
        }.runTaskTimer(pl, 0L, 5L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        Long u = telepathy.get(e.getPlayer().getUniqueId());
        if (u != null && u > now()) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(Component.text("You cannot speak while reading a mind.", NamedTextColor.GRAY));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Long u = telepathy.get(p.getUniqueId());
        if (u == null || u < now()) return;
        if (U.isBound(e.getCurrentItem()) || U.isBound(e.getCursor())) {
            e.setCancelled(true);
            return;
        }
        if (e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0) {
            ItemStack hot = p.getInventory().getItem(e.getHotbarButton());
            if (U.isBound(hot)) e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Long u = telepathy.get(p.getUniqueId());
        if (u == null || u < now()) return;
        if (U.isBound(e.getOldCursor())) e.setCancelled(true);
    }

    // ---------------- Beautiful Stranger ----------------
    private void stranger(Player p) {
        if (!Cd.ready(p, "beautifulstranger", "Beautiful Stranger")) return;
        Player t = U.nearestEnemyPlayer(p, U.n("powers.beautifulstranger.radius", 8));
        if (t == null) {
            U.msg(p, NamedTextColor.GRAY, "Nobody close enough to charm.");
            return;
        }
        Cd.start(p, "beautifulstranger", U.n("powers.beautifulstranger.cooldown-seconds", 30));
        Location l = t.getLocation();
        l.setYaw(l.getYaw() + 180f);
        t.teleport(l);
        U.fx(t, PotionEffectType.BLINDNESS, 60, 0);
        U.fx(t, PotionEffectType.SLOWNESS, 60, 1);
        charmed.put(t.getUniqueId(), new Lock(p.getUniqueId(), now() + 2000L));
        ItemStack held = t.getInventory().getItemInMainHand();
        if (held.getType() != Material.AIR && !U.isBound(held)) {
            ItemStack stolen = held.clone();
            t.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
            Map<Integer, ItemStack> left = p.getInventory().addItem(stolen);
            for (ItemStack s : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), s);
            U.msg(p, NamedTextColor.LIGHT_PURPLE, "You charmed " + t.getName() + " and took their item.");
        } else {
            U.msg(p, NamedTextColor.LIGHT_PURPLE, "You charmed " + t.getName() + ".");
        }
        U.msg(t, NamedTextColor.LIGHT_PURPLE, "You were dazzled by a beautiful stranger!");
        p.getWorld().spawnParticle(Particle.HEART, t.getLocation().add(0, 2, 0), 8, 0.4, 0.3, 0.4, 0);
    }

    // ---------------- damage hooks ----------------
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        Entity victim = e.getEntity();
        Player attacker = U.playerDamager(e);
        long now = now();

        Lock f = frozen.get(victim.getUniqueId());
        if (f != null) {
            if (f.until() < now) frozen.remove(victim.getUniqueId());
            else if (attacker != null && attacker.getUniqueId().equals(f.caster())) {
                e.setDamage(e.getDamage() * U.n("powers.frost.damage-bonus", 1.2));
            }
        }
        Lock l = locked.get(victim.getUniqueId());
        if (l != null) {
            if (l.until() < now) locked.remove(victim.getUniqueId());
            else if (attacker != null && attacker.getUniqueId().equals(l.caster())) {
                e.setDamage(e.getDamage() * U.n("powers.lockpot.damage-bonus", 1.15));
            }
        }
        if (e.getDamager() instanceof Player hitter) {
            Lock c = charmed.get(hitter.getUniqueId());
            if (c != null) {
                if (c.until() < now) charmed.remove(hitter.getUniqueId());
                else if (victim.getUniqueId().equals(c.caster())) e.setCancelled(true);
            }
        }
        if (victim instanceof Player vp && U.has(vp, "beautiful stranger") && e.getDamager() instanceof Projectile) {
            e.setDamage(e.getDamage() * (e.getDamager() instanceof Arrow ? 0.7 : 0.85));
        }
    }

    // ---------------- movement locks ----------------
    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null) return;
        long now = now();
        boolean movedXZ = from.getX() != to.getX() || from.getZ() != to.getZ();
        if (movedXZ) {
            Long r = rooted.get(id);
            if (r != null) {
                if (r > now) {
                    holdXZ(e);
                    return;
                }
                rooted.remove(id);
            }
            if (isLocked(id)) {
                holdXZ(e);
                return;
            }
        }
        if ((from.getBlockX() != to.getBlockX() || from.getBlockZ() != to.getBlockZ()) && U.has(p, "frost")) {
            walker(p, to);
        }
    }

    private void holdXZ(PlayerMoveEvent e) {
        Location from = e.getFrom().clone();
        Location to = e.getTo();
        if (to == null) return;
        from.setY(to.getY());
        from.setYaw(to.getYaw());
        from.setPitch(to.getPitch());
        e.setTo(from);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSprint(PlayerToggleSprintEvent e) {
        if (!e.isSprinting()) return;
        UUID id = e.getPlayer().getUniqueId();
        Long ns = noSprint.get(id);
        if ((ns != null && ns > now()) || isLocked(id)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p) || !isLocked(p.getUniqueId())) return;
        if (e.getEntity() instanceof ThrownPotion || e.getEntity() instanceof EnderPearl) {
            e.setCancelled(true);
            U.msg(p, NamedTextColor.DARK_RED, "You are locked down - you can't throw that!");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer();
        if (!isLocked(p.getUniqueId())) return;
        Material m = e.getItem().getType();
        if (m == Material.POTION || m == Material.CHORUS_FRUIT) {
            e.setCancelled(true);
            U.msg(p, NamedTextColor.DARK_RED, "You are locked down - you can't use that!");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        PlayerTeleportEvent.TeleportCause c = e.getCause();
        if ((c == PlayerTeleportEvent.TeleportCause.ENDER_PEARL || c == PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT)
                && isLocked(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onGlide(EntityToggleGlideEvent e) {
        if (e.getEntity() instanceof Player p && e.isGliding() && isLocked(p.getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEffect(EntityPotionEffectEvent e) {
        if (e.getEntity() instanceof Player p && U.has(p, "light") && e.getNewEffect() != null
                && e.getNewEffect().getType() == PotionEffectType.GLOWING) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        rooted.remove(id);
        noSprint.remove(id);
        locked.remove(id);
        frozen.remove(id);
        charmed.remove(id);
        telepathy.remove(id);
    }

    List<UUID> debugLocked() {
        return new ArrayList<>(locked.keySet());
    }
}
