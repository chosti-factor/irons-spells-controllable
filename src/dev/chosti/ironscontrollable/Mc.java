package dev.chosti.ironscontrollable;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * The only place that touches Minecraft directly. This mod is compiled without
 * a deobfuscation step, so Minecraft members are written by their SRG names
 * (the names Forge 1.20.1 uses at runtime). These are fixed for all of 1.20.1.
 */
final class Mc {
    private Mc() {}

    static Minecraft mc()                    { return Minecraft.m_91087_(); }
    static boolean screenOpen()              { Minecraft mc = mc(); return mc != null && mc.f_91080_ != null; }
    static boolean mouseGrabbed()            { Minecraft mc = mc(); return mc != null && mc.f_91067_ != null && mc.f_91067_.m_91600_(); }
    static Window window()                   { return mc().m_91268_(); }
    static long windowHandle()               { return window().m_85439_(); }   // Window.getWindow()
    static int screenWidth()                 { return window().m_85443_(); }   // Window.getScreenWidth()
    static int screenHeight()                { return window().m_85444_(); }   // Window.getScreenHeight()
    static void setDown(KeyMapping k, boolean down) { k.m_7249_(down); }       // KeyMapping.setDown()
    static boolean isDown(KeyMapping k)              { return k.m_90857_(); }    // KeyMapping.isDown()
}
