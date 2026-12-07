package beta.teneitri.powerboundaddon;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Level;

/** Routes the F key (swap hands) to the add-on's power implementations. */
final class Dispatcher implements Listener {
    private final Map<String, Consumer<Player>> powers = new HashMap<>();

    void register(String tag, Consumer<Player> action) {
        powers.put(tag, action);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        for (String t : p.getScoreboardTags()) {
            Consumer<Player> a = powers.get(t);
            if (a != null) {
                e.setCancelled(true);
                try {
                    a.accept(p);
                } catch (Throwable ex) {
                    PowerboundMain.get().getLogger().log(Level.WARNING, "Power '" + t + "' failed", ex);
                }
                return;
            }
        }
    }
}
