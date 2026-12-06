package dev.chosti.ironscontrollable;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Iron's Spells 'n Spellbooks x Controllable compatibility.
 * Client-only: does nothing on a dedicated server.
 */
@Mod(IronsControllable.MOD_ID)
public class IronsControllable {
    public static final String MOD_ID = "ironscontrollable";

    public IronsControllable() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            Settings.load();
            announce();
            // Separate class so client-only types are never loaded on a server.
            ClientCompat.init(FMLJavaModLoadingContext.get().getModEventBus());
        }
    }

    /** Startup message in latest.log and on Forge's loading screen. */
    private static void announce() {
        String msg = "Iron's & Controllable Compatibility Layer v" + BuildInfo.VERSION + " is on!";
        ClientCompat.LOG.info(msg);
        // Loading-screen text: looked up by name so a Forge change can't break startup.
        for (String cls : new String[]{
                "net.minecraftforge.fml.loading.progress.StartupNotificationManager",
                "net.minecraftforge.fml.loading.progress.StartupMessageManager",
                "net.minecraftforge.fml.StartupMessageManager"}) {
            try {
                Class.forName(cls).getMethod("addModMessage", String.class).invoke(null, msg);
                return;
            } catch (Throwable ignored) {
                // try the next name
            }
        }
    }
}
