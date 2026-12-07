package beta.teneitri.powerboundaddon;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Hides a player's armour and held items from other players (vanilla invisibility still shows them). */
final class ArmorHider {
    private static final Map<UUID, BukkitTask> TASKS = new HashMap<>();
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.HAND, EquipmentSlot.OFF_HAND};

    private ArmorHider() {}

    static void hide(Player p, int ticks) {
        show(p);
        int[] left = {ticks};
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || left[0] <= 0) {
                    cancel();
                    TASKS.remove(p.getUniqueId());
                    if (p.isOnline()) push(p, false);
                    return;
                }
                left[0] -= 5;
                push(p, true);
            }
        }.runTaskTimer(PowerboundMain.get(), 0L, 5L);
        TASKS.put(p.getUniqueId(), task);
    }

    static void show(Player p) {
        BukkitTask t = TASKS.remove(p.getUniqueId());
        if (t != null) t.cancel();
        if (p.isOnline()) push(p, false);
    }

    static void restoreAll() {
        List<UUID> ids = new ArrayList<>(TASKS.keySet());
        for (UUID id : ids) {
            Player p = Bukkit.getPlayer(id);
            BukkitTask t = TASKS.remove(id);
            if (t != null) t.cancel();
            if (p != null) push(p, false);
        }
    }

    private static void push(Player p, boolean hide) {
        Map<EquipmentSlot, ItemStack> m = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot s : SLOTS) {
            if (hide) {
                m.put(s, new ItemStack(Material.AIR));
            } else {
                ItemStack real = p.getInventory().getItem(s);
                m.put(s, real == null ? new ItemStack(Material.AIR) : real);
            }
        }
        for (Player v : p.getWorld().getPlayers()) {
            if (!v.equals(p) && v.getLocation().distanceSquared(p.getLocation()) < 96 * 96) {
                v.sendEquipmentChange(p, m);
            }
        }
    }
}
