package beta.teneitri.powerboundaddon;

import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;

import java.util.Locale;

/** Hooks the main plugin's /powerreload and /resetcooldown, and provides /powercategory. */
final class CommandHooks implements Listener, CommandExecutor {
    private final JavaPlugin pl;

    CommandHooks(JavaPlugin pl) {
        this.pl = pl;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent e) {
        String raw = e.getMessage();
        if (raw.length() < 2) return;
        handle(raw.substring(1), e.getPlayer(), e.getPlayer().isOp());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsoleCommand(ServerCommandEvent e) {
        handle(e.getCommand(), null, true);
    }

    private void handle(String raw, Player sender, boolean op) {
        if (!op) return;
        String[] a = raw.trim().split("\\s+");
        if (a.length == 0) return;
        String cmd = a[0].toLowerCase(Locale.ROOT);
        int colon = cmd.indexOf(':');
        if (colon >= 0) cmd = cmd.substring(colon + 1);

        if (cmd.equals("powerreload")) {
            Bukkit.getScheduler().runTaskLater(pl, () -> {
                Addon.reloadCfg();
                Categories.load(Addon.cfg());
                Old.applyOverrides();
            }, 3L);
            return;
        }
        if (cmd.equals("resetcooldown")) {
            Player target = null;
            String power = "all";
            if (a.length == 1) {
                target = sender;
            } else if (a.length == 2) {
                Player named = Bukkit.getPlayerExact(a[1]);
                if (named != null) target = named;
                else {
                    target = sender;
                    power = a[1];
                }
            } else {
                target = Bukkit.getPlayerExact(a[1]);
                power = a[2];
            }
            if (target != null) Cd.clear(target.getUniqueId(), power);
        }
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] args) {
        Player p;
        if (args.length > 0) {
            if (!s.isOp()) {
                s.sendMessage("Only operators can look up other players.");
                return true;
            }
            p = Bukkit.getPlayerExact(args[0]);
            if (p == null) {
                s.sendMessage("Player not found.");
                return true;
            }
        } else if (s instanceof Player self) {
            p = self;
        } else {
            s.sendMessage("Usage: /powercategory <player>");
            return true;
        }
        String cat = Categories.of(p);
        if (cat == null) {
            s.sendMessage(p.getName() + " has no power category.");
            return true;
        }
        String name = cat.substring(0, 1).toUpperCase(Locale.ROOT) + cat.substring(1);
        s.sendMessage(net.kyori.adventure.text.Component.text(
                p.getName() + " is " + name + ": " + Categories.PASSIVES.getOrDefault(cat, ""), NamedTextColor.AQUA));
        return true;
    }
}
