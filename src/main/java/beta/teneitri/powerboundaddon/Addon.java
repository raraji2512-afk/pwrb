package beta.teneitri.powerboundaddon;

import org.bukkit.Bukkit;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** Wires the V1.14 reworks into the main plugin. */
final class Addon {
    /** Listener classes of the original code that the reworks replace. */
    private static final Set<String> REPLACED = Set.of(
            "ArcherPowerListener", "BeautifulStrangerPowerListener", "BreweryPowerListener",
            "ChiwawaPowerListener", "DashPowerListener", "DreamerPowerListener", "FadeOutPowerListener",
            "FrostPowerListener", "GravityPowerListener", "LightPowerListener", "LightingPowerListener",
            "LockPotPowerListener", "MinerPowerListener", "ParrotPowerListener", "RagdollPowerListener",
            "ShadowPowerListener", "SlimePowerListener", "TankPowerListener", "TelepathyPowerListener",
            "TeleportPowerListener", "TimePowerListener", "VoidPowerListener", "VampirePowerListener",
            "WitchPowerListener", "AcePowerListener");

    private static YamlConfiguration cfg;
    private static UtilityPowers utility;

    private Addon() {}

    /** The V1.14 settings (plugins/powerboundSMP/addon-config.yml). */
    static YamlConfiguration cfg() {
        return cfg;
    }

    static void reloadCfg() {
        loadCfg(PowerboundMain.get());
    }

    private static void loadCfg(JavaPlugin plugin) {
        File f = new File(plugin.getDataFolder(), "addon-config.yml");
        if (!f.exists()) plugin.saveResource("addon-config.yml", false);
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        InputStream in = plugin.getResource("addon-config.yml");
        if (in != null) {
            y.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
        }
        cfg = y;
    }

    static void start(JavaPlugin plugin) {
        loadCfg(plugin);
        int removed = unregisterOld(plugin);
        plugin.getLogger().info("V1.14: switched off " + removed + " original power listeners (replaced by the new versions).");

        Cd.load();
        Categories.load(cfg);

        Dispatcher dispatcher = new Dispatcher();
        PluginManager pm = plugin.getServer().getPluginManager();
        pm.registerEvents(dispatcher, plugin);
        pm.registerEvents(new MobilityPowers(plugin, dispatcher), plugin);
        pm.registerEvents(new ControlPowers(plugin, dispatcher), plugin);
        pm.registerEvents(new CombatPowers(plugin, dispatcher), plugin);
        utility = new UtilityPowers(plugin, dispatcher);
        pm.registerEvents(utility, plugin);
        pm.registerEvents(new Passives(plugin), plugin);
        CommandHooks hooks = new CommandHooks(plugin);
        pm.registerEvents(hooks, plugin);
        if (plugin.getCommand("powercategory") != null) {
            plugin.getCommand("powercategory").setExecutor(hooks);
        }

        Bukkit.getScheduler().runTaskTimer(plugin, new Ticker(plugin), 20L, 10L);
        Bukkit.getScheduler().runTaskLater(plugin, Old::applyOverrides, 1L);
        Bukkit.getScheduler().runTaskTimer(plugin, Cd::save, 6000L, 6000L);
    }

    static void stop() {
        Cd.save();
        ArmorHider.restoreAll();
        if (utility != null) utility.cleanup();
        for (Player p : Bukkit.getOnlinePlayers()) {
            U.mod(p, "max_health", "tank_hp", 0, AttributeModifier.Operation.ADD_NUMBER, false);
            U.mod(p, "knockback_resistance", "chiwawa_kb", 0, AttributeModifier.Operation.ADD_NUMBER, false);
            U.mod(p, "knockback_resistance", "bruiser_kb", 0, AttributeModifier.Operation.ADD_NUMBER, false);
        }
    }

    private static int unregisterOld(JavaPlugin plugin) {
        Set<Listener> found = new HashSet<>();
        for (HandlerList hl : HandlerList.getHandlerLists()) {
            for (RegisteredListener rl : hl.getRegisteredListeners()) {
                if (rl.getPlugin().equals(plugin) && REPLACED.contains(rl.getListener().getClass().getSimpleName())) {
                    found.add(rl.getListener());
                }
            }
        }
        for (Listener l : found) HandlerList.unregisterAll(l);
        return found.size();
    }
}
