package beta.teneitri.powerboundaddon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Shared helpers. */
final class U {
    static final Random RNG = new Random();

    /** Every power tag the main plugin knows about. */
    static final Set<String> POWERS = Set.of(
            "archer", "beautiful stranger", "cheesecake", "chiwawa", "dash", "dreamer", "fade out", "slime",
            "frost", "gravity", "light", "lighting", "lock pot", "miner", "phoenix", "ragdoll", "shadow", "tank",
            "telepathy", "teleport", "time", "void", "witch", "parrot", "return_by_death", "omnipresence",
            "lifeline", "brewery", "priest", "poseidon", "guardian_angel", "ace", "vampire", "necromancer",
            "wolf", "wardens_echo", "honoured");

    private U() {}

    // ---------- config ----------
    static double n(String path, double def) {
        return Addon.cfg().getDouble(path, def);
    }

    static boolean b(String path, boolean def) {
        return Addon.cfg().getBoolean(path, def);
    }

    static int ticks(String path, double defSeconds) {
        return (int) Math.round(n(path, defSeconds) * 20.0);
    }

    // ---------- tags / messages ----------
    static boolean has(Entity e, String tag) {
        return e.getScoreboardTags().contains(tag);
    }

    static String currentPower(Player p) {
        for (String t : p.getScoreboardTags()) {
            if (POWERS.contains(t)) return t;
        }
        return "";
    }

    static void msg(Player p, NamedTextColor c, String text) {
        p.sendMessage(Component.text(text, c));
    }

    static void snd(Location l, Sound s, float vol, float pitch) {
        if (l.getWorld() != null) l.getWorld().playSound(l, s, vol, pitch);
    }

    static void fx(LivingEntity e, PotionEffectType t, int ticks, int amp) {
        e.addPotionEffect(new PotionEffect(t, ticks, amp, false, true, true));
    }

    static void fxQuiet(LivingEntity e, PotionEffectType t, int ticks, int amp) {
        e.addPotionEffect(new PotionEffect(t, ticks, amp, false, false, true));
    }

    /** Re-applies an effect only when it is missing or about to run out. */
    static void keep(LivingEntity e, PotionEffectType t, int amp, int dur) {
        PotionEffect cur = e.getPotionEffect(t);
        if (cur == null || cur.getAmplifier() < amp || (!cur.isInfinite() && cur.getDuration() < 40)) {
            e.addPotionEffect(new PotionEffect(t, dur, amp, false, false, true));
        }
    }

    // ---------- targeting ----------
    static boolean sameTeam(Player a, Player b) {
        ScoreboardManager sm = Bukkit.getScoreboardManager();
        if (sm == null) return false;
        Scoreboard sb = sm.getMainScoreboard();
        Team ta = sb.getEntryTeam(a.getName());
        Team tb = sb.getEntryTeam(b.getName());
        return ta != null && tb != null && ta.getName().equals(tb.getName());
    }

    /** True for the caster, teammates, pets, villagers, armour stands, creative/spectator players and the caster's necromancer minions. */
    static boolean friendly(Player caster, Entity e) {
        if (e.equals(caster)) return true;
        if (e instanceof ArmorStand || e instanceof AbstractVillager) return true;
        if (e instanceof Tameable t && t.isTamed()) return true;
        if (e instanceof Player o) {
            GameMode gm = o.getGameMode();
            if (gm == GameMode.SPECTATOR || gm == GameMode.CREATIVE) return true;
            return sameTeam(caster, o);
        }
        for (String tag : e.getScoreboardTags()) {
            if (tag.startsWith("necromancer_owner:")) {
                try {
                    UUID id = UUID.fromString(tag.substring("necromancer_owner:".length()));
                    if (id.equals(caster.getUniqueId())) return true;
                    Player owner = Bukkit.getPlayer(id);
                    if (owner != null && sameTeam(caster, owner)) return true;
                } catch (IllegalArgumentException ignored) {
                    // not a UUID tag
                }
            }
        }
        return !(e instanceof LivingEntity);
    }

    /** Something a power may hurt: a non-friendly player or a hostile mob. */
    static boolean target(Player caster, Entity e) {
        if (friendly(caster, e)) return false;
        return e instanceof Player || e instanceof Enemy;
    }

    static List<LivingEntity> targets(Player p, double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (e instanceof LivingEntity le && target(p, e)
                    && p.getLocation().distanceSquared(e.getLocation()) <= r * r) {
                out.add(le);
            }
        }
        return out;
    }

    static Player nearestEnemyPlayer(Player p, double r) {
        Player best = null;
        double bd = Double.MAX_VALUE;
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (e instanceof Player o && target(p, o)) {
                double d = p.getLocation().distanceSquared(o.getLocation());
                if (d <= r * r && d < bd) {
                    bd = d;
                    best = o;
                }
            }
        }
        return best;
    }

    static Player playerDamager(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p) return p;
        if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player p2) return p2;
        return null;
    }

    // ---------- world helpers ----------
    static boolean safeStand(Location l) {
        World w = l.getWorld();
        if (w == null) return false;
        if (l.getBlockY() <= w.getMinHeight() || l.getBlockY() >= w.getMaxHeight() - 2) return false;
        Block feet = l.getBlock();
        Block head = feet.getRelative(0, 1, 0);
        Block below = feet.getRelative(0, -1, 0);
        if (!feet.isPassable() || !head.isPassable() || feet.isLiquid() || head.isLiquid()) return false;
        switch (below.getType()) {
            case LAVA, MAGMA_BLOCK, FIRE, CACTUS -> {
                return false;
            }
            default -> {
            }
        }
        return feet.getType() != org.bukkit.Material.FIRE && feet.getType() != org.bukkit.Material.CACTUS;
    }

    /** Night for vampire purposes: dark overworld, thunderstorm, or any Nether/End. */
    static boolean isNight(World w) {
        if (w.getEnvironment() != World.Environment.NORMAL) return true;
        return w.getTime() >= 12300 || w.hasStorm();
    }

    static boolean isBound(ItemStack it) {
        if (it == null || it.getType().isAir() || !it.hasItemMeta()) return false;
        ItemMeta m = it.getItemMeta();
        if (m == null) return false;
        @SuppressWarnings("deprecation")
        List<String> lore = m.getLore();
        if (lore == null) return false;
        for (String s : lore) {
            if (s != null && s.contains("powerbound:")) return true;
        }
        return false;
    }

    static void knockAway(Entity from, LivingEntity to, double power, double y) {
        Vector v = to.getLocation().toVector().subtract(from.getLocation().toVector());
        v.setY(0);
        if (v.lengthSquared() < 0.0001) v = from.getLocation().getDirection().clone().setY(0);
        if (v.lengthSquared() < 0.0001) v = new Vector(1, 0, 0);
        v.normalize().multiply(power);
        v.setY(y);
        to.setVelocity(v);
    }

    // ---------- attributes ----------
    static Attribute attr(String name) {
        Attribute a = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(name));
        if (a == null) a = Registry.ATTRIBUTE.get(NamespacedKey.minecraft("generic." + name));
        return a;
    }

    static AttributeInstance inst(Player p, String name) {
        Attribute a = attr(name);
        return a == null ? null : p.getAttribute(a);
    }

    static double maxHealth(Player p) {
        AttributeInstance in = inst(p, "max_health");
        return in == null ? 20.0 : in.getValue();
    }

    /** Adds or removes a named modifier so it matches {@code want}. */
    static void mod(Player p, String attrName, String key, double amount, AttributeModifier.Operation op, boolean want) {
        AttributeInstance in = inst(p, attrName);
        if (in == null) return;
        NamespacedKey nk = new NamespacedKey(PowerboundMain.get(), key);
        AttributeModifier cur = null;
        for (AttributeModifier m : in.getModifiers()) {
            if (nk.equals(m.getKey())) {
                cur = m;
                break;
            }
        }
        if (want) {
            if (cur != null && cur.getAmount() == amount) return;
            if (cur != null) in.removeModifier(cur);
            in.addModifier(new AttributeModifier(nk, amount, op, EquipmentSlotGroup.ANY));
        } else if (cur != null) {
            in.removeModifier(cur);
        }
    }
}
