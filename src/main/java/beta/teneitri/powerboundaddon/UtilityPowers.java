package beta.teneitri.powerboundaddon;

import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Miner, Void, Vampire and the Poseidon extras. */
final class UtilityPowers implements Listener {
    private final JavaPlugin pl;
    private final Map<Material, ItemStack> smelt = new HashMap<>();
    private final List<Entity> markers = new ArrayList<>();

    UtilityPowers(JavaPlugin pl, Dispatcher d) {
        this.pl = pl;
        d.register("miner", this::minerPulse);
        d.register("void", this::voidWave);
        d.register("vampire", this::vampireBite);
        buildSmeltTable();
    }

    void cleanup() {
        for (Entity e : markers) {
            if (e.isValid()) e.remove();
        }
        markers.clear();
    }

    // ---------------- Miner ----------------
    private void buildSmeltTable() {
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe r = it.next();
            if (r instanceof FurnaceRecipe fr) {
                RecipeChoice c = fr.getInputChoice();
                if (c instanceof RecipeChoice.MaterialChoice mc) {
                    for (Material m : mc.getChoices()) smelt.putIfAbsent(m, fr.getResult());
                }
            }
        }
    }

    private static boolean isOre(Material m) {
        return m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
    }

    private void minerPulse(Player p) {
        if (!Cd.ready(p, "miner", "Ore pulse")) return;
        int r = (int) U.n("powers.miner.pulse-radius", 12);
        World w = p.getWorld();
        Location c = p.getLocation();
        int cx = c.getBlockX();
        int cy = c.getBlockY();
        int cz = c.getBlockZ();
        List<Entity> mine = new ArrayList<>();
        int max = 60;
        outer:
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    Block b = w.getBlockAt(cx + dx, cy + dy, cz + dz);
                    if (!isOre(b.getType())) continue;
                    BlockDisplay d = w.spawn(b.getLocation(), BlockDisplay.class, disp -> {
                        disp.setBlock(b.getBlockData());
                        disp.setGlowing(true);
                        disp.setGlowColorOverride(Color.fromRGB(255, 215, 0));
                        disp.setVisibleByDefault(false);
                        disp.setPersistent(false);
                    });
                    p.showEntity(pl, d);
                    mine.add(d);
                    markers.add(d);
                    if (mine.size() >= max) break outer;
                }
            }
        }
        if (mine.isEmpty()) {
            Cd.start(p, "miner", 3);
            U.msg(p, NamedTextColor.GRAY, "No ore nearby.");
            return;
        }
        Cd.start(p, "miner", U.n("powers.miner.cooldown-seconds", 40));
        U.msg(p, NamedTextColor.GOLD, "Ore pulse: " + mine.size() + " ores highlighted.");
        U.snd(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.8f);
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            for (Entity e : mine) {
                if (e.isValid()) e.remove();
            }
            markers.removeAll(mine);
        }, 160L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (!U.has(p, "miner") || p.getGameMode() == GameMode.CREATIVE) return;
        Block b = e.getBlock();
        if (!isOre(b.getType())) return;
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (tool.containsEnchantment(Enchantment.SILK_TOUCH)) return;
        Collection<ItemStack> drops = b.getDrops(tool, p);
        if (drops.isEmpty()) return;
        boolean doSmelt = U.RNG.nextDouble() < U.n("powers.miner.smelt-chance", 0.5);
        boolean bonus = U.RNG.nextDouble() < U.n("powers.miner.bonus-drop-chance", 0.25);
        e.setDropItems(false);
        Location at = b.getLocation().add(0.5, 0.5, 0.5);
        boolean smelted = false;
        for (ItemStack d : drops) {
            ItemStack out = d.clone();
            if (doSmelt) {
                ItemStack s = smelt.get(d.getType());
                if (s != null) {
                    out = new ItemStack(s.getType(), d.getAmount() * Math.max(1, s.getAmount()));
                    smelted = true;
                }
            }
            if (bonus) out.setAmount(out.getAmount() + 1);
            b.getWorld().dropItemNaturally(at, out);
        }
        if (smelted) b.getWorld().spawnParticle(Particle.FLAME, at, 12, 0.3, 0.3, 0.3, 0.02);
        if (bonus) U.msg(p, NamedTextColor.GOLD, "Bonus drop!");
    }

    // ---------------- Void ----------------
    private void voidWave(Player p) {
        if (!Cd.ready(p, "void", "Void")) return;
        Cd.start(p, "void", U.n("powers.void.cooldown-seconds", 25));
        for (LivingEntity t : U.targets(p, U.n("powers.void.radius", 6))) {
            U.fx(t, PotionEffectType.BLINDNESS, 100, 0);
            U.fx(t, PotionEffectType.WITHER, 100, 1);
            Location dest = t.getLocation().clone().add(0, -4, 0);
            if (U.safeStand(dest)) t.teleport(dest);
            t.getWorld().spawnParticle(Particle.SQUID_INK, t.getLocation().add(0, 1, 0), 25, 0.4, 0.6, 0.4, 0.02);
        }
        U.snd(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.4f);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBedrock(PlayerInteractEvent e) {
        if (e.getAction() != Action.LEFT_CLICK_BLOCK || e.getClickedBlock() == null || e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (!U.has(p, "void")) return;
        Block b = e.getClickedBlock();
        if (b.getType() != Material.BEDROCK) return;
        if (!p.getInventory().getItemInMainHand().getType().name().contains("PICKAXE")) return;
        World w = b.getWorld();
        int y = b.getY();
        boolean deny = w.getEnvironment() == World.Environment.THE_END
                || y <= w.getMinHeight() + 4
                || (w.getEnvironment() == World.Environment.NETHER && y >= 123);
        if (deny) {
            U.msg(p, NamedTextColor.GRAY, "This bedrock is part of the world's edge and cannot be broken.");
            return;
        }
        BlockBreakEvent be = new BlockBreakEvent(b, p);
        Bukkit.getPluginManager().callEvent(be);
        if (be.isCancelled()) return;
        b.setType(Material.AIR);
        w.dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), new ItemStack(Material.BEDROCK));
        w.spawnParticle(Particle.SQUID_INK, b.getLocation().add(0.5, 0.5, 0.5), 15, 0.3, 0.3, 0.3, 0.02);
        U.snd(b.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.4f);
    }

    // ---------------- Vampire ----------------
    private void vampireBite(Player p) {
        if (!Cd.ready(p, "vampire", "Bite")) return;
        Cd.start(p, "vampire", U.n("vampire.bite-cooldown-seconds", 1800));
        Vector dir = p.getLocation().getDirection().clone().normalize().multiply(1.4);
        dir.setY(0.2);
        p.setVelocity(dir);
        U.snd(p.getLocation(), Sound.ENTITY_BAT_DEATH, 1f, 0.5f);
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!p.isOnline() || p.isDead()) return;
            Player t = U.nearestEnemyPlayer(p, 3.0);
            if (t == null) {
                U.msg(p, NamedTextColor.GRAY, "Your bite found nothing.");
                return;
            }
            AttributeInstance mh = U.inst(p, "max_health");
            if (mh != null) {
                double cap = U.n("vampire.max-hearts", 25) * 2.0;
                mh.setBaseValue(Math.min(cap, mh.getBaseValue() + 2.0));
            }
            t.damage(1.0, p);
            U.fx(t, PotionEffectType.BLINDNESS, 60, 0);
            p.setHealth(Math.min(U.maxHealth(p), p.getHealth() + 4.0));
            p.getWorld().spawnParticle(Particle.DUST, t.getLocation().add(0, 1.2, 0), 25, 0.3, 0.4, 0.3, 0,
                    new Particle.DustOptions(Color.fromRGB(150, 0, 0), 1.4f));
            U.snd(t.getLocation(), Sound.ENTITY_PHANTOM_BITE, 1f, 0.6f);
            U.msg(p, NamedTextColor.DARK_RED, "You drain a heart from " + t.getName() + ".");
            U.msg(t, NamedTextColor.DARK_RED, "A vampire bites you!");
        }, 3L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player a)) return;
        if (U.has(a, "vampire") && !(e.getEntity() instanceof Player v && U.has(v, "vampire"))) {
            double mult = U.isNight(a.getWorld())
                    ? U.n("vampire.night-damage-multiplier", 2.0)
                    : U.n("vampire.day-damage-multiplier", 1.0);
            if (mult != 1.0) e.setDamage(e.getDamage() * mult);
        }
        if (U.has(a, "poseidon") && a.getWorld().hasStorm()) {
            e.setDamage(e.getDamage() * U.n("powers.poseidon.rain-damage-multiplier", 1.1));
        }
    }

    // ---------------- Poseidon rain limit ----------------
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwapObserve(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!U.has(p, "poseidon")) return;
        World w = p.getWorld();
        boolean before = w.hasStorm();
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!before && w.hasStorm()) {
                w.setWeatherDuration((int) (Addon.cfg()
                        .getDouble("overrides.poseidon-rain-max-seconds", 120) * 20));
            }
        }, 1L);
    }
}
