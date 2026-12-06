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
            // Separate class so client-only types are never loaded on a server.
            ClientCompat.init(FMLJavaModLoadingContext.get().getModEventBus());
        }
    }
}
