package beta.teneitri.powerboundaddon;

import beta.teneitri.powerboundSMP.voidreaver.VoidreaverMain;

/**
 * The merged plugin's main class: the original Powerbound SMP plugin plus the V1.14 reworks.
 * It runs the original onEnable first, then switches the replaced powers over to the new code.
 */
public final class PowerboundMain extends VoidreaverMain {
    private static PowerboundMain instance;

    static PowerboundMain get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        super.onEnable();
        if (!isEnabled()) return;
        try {
            Addon.start(this);
        } catch (Throwable t) {
            getLogger().log(java.util.logging.Level.SEVERE,
                    "V1.14 rework failed to start - the original V1.13 powers stay active", t);
        }
    }

    @Override
    public void onDisable() {
        try {
            Addon.stop();
        } catch (Throwable t) {
            getLogger().warning("V1.14 shutdown error: " + t);
        }
        super.onDisable();
    }
}
