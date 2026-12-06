package dev.chosti.ironscontrollable;

import com.mrcrayfish.controllable.Controllable;
import com.mrcrayfish.controllable.client.ControllerInput;
import com.mrcrayfish.controllable.client.binding.BindingContext;
import com.mrcrayfish.controllable.client.binding.BindingRegistry;
import com.mrcrayfish.controllable.client.binding.ButtonBinding;
import com.mrcrayfish.controllable.client.input.Buttons;
import com.mrcrayfish.controllable.client.input.Controller;
import com.mrcrayfish.controllable.event.ControllerEvents;
import io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import io.redspace.ironsspellbooks.player.KeyMappings;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * How it works, and why it should survive updates of either mod:
 *
 *  - Cast / spell wheel: our controller buttons simply press Iron's OWN key mappings
 *    (KeyMapping.setDown), so Iron's own casting and wheel logic runs unchanged.
 *  - Picking on the wheel: Iron's wheel reads the mouse cursor's angle around the
 *    screen centre. While the wheel is open, the right stick places the real cursor
 *    in that direction (the same GLFW call Controllable itself uses).
 *  - Next / previous spell: calls Iron's public scroll handler.
 *
 * Every piece is guarded: if an update of Iron's or Controllable changes something,
 * that one feature switches itself off and logs a warning instead of crashing.
 */
final class ClientCompat {
    static final Logger LOG = LoggerFactory.getLogger("IronsControllable");

    private static final String CATEGORY = "ironscontrollable.category";

    // Defaults chosen from buttons Controllable leaves free in-game (B), plus D-pad left
    // (shared with Pick Block by default; unbind Pick Block in Controllable if you like).
    static ButtonBinding CAST;
    static ButtonBinding WHEEL;
    static ButtonBinding NEXT_SPELL;
    static ButtonBinding PREV_SPELL;

    // Previous-tick button states, for our own edge detection.
    private static boolean castWas, wheelWas, nextWas, prevWas;

    // Feature kill-switches (flip off on the first error).
    private static boolean keysOk = true, wheelOk = true, scrollOk = true, cameraOk = true;

    // Wheel cursor state.
    private static boolean cursorHidden;
    private static boolean wheelWasActive;
    private static boolean stickLogged;

    /** How far the stick must be pushed before it picks a direction (0..1). */
    private static final float STICK_THRESHOLD = 0.45f;

    private static final int GLFW_CURSOR = 0x00033001;
    private static final int GLFW_CURSOR_NORMAL = 0x00034001;
    private static final int GLFW_CURSOR_HIDDEN = 0x00034002;

    private ClientCompat() {}

    static void init(IEventBus modBus) {
        modBus.addListener(EventPriority.NORMAL, false, FMLClientSetupEvent.class,
                e -> e.enqueueWork(ClientCompat::registerBindings));
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, false, TickEvent.ClientTickEvent.class,
                ClientCompat::onClientTick);
        try {
            // Returning true cancels Controllable's right-stick camera turn for this frame.
            ControllerEvents.UPDATE_CAMERA.register((yaw, pitch) -> cameraOk && wheelActive());
        } catch (Throwable t) {
            cameraOk = false;
            LOG.warn("Could not hook Controllable camera event; the view may turn while using the spell wheel", t);
        }
    }

    private static void registerBindings() {
        try {
            CAST       = new ButtonBinding(Buttons.B,         "ironscontrollable.binding.cast",       CATEGORY, BindingContext.IN_GAME);
            WHEEL      = new ButtonBinding(Buttons.DPAD_LEFT, "ironscontrollable.binding.spell_wheel", CATEGORY, BindingContext.IN_GAME);
            NEXT_SPELL = new ButtonBinding(-1,                "ironscontrollable.binding.next_spell",  CATEGORY, BindingContext.IN_GAME);
            PREV_SPELL = new ButtonBinding(-1,                "ironscontrollable.binding.prev_spell",  CATEGORY, BindingContext.IN_GAME);
            BindingRegistry reg = BindingRegistry.getInstance();
            reg.register(CAST);
            reg.register(WHEEL);
            reg.register(NEXT_SPELL);
            reg.register(PREV_SPELL);
            if (Settings.light()) LOG.info("Registered controller bindings: Cast Spell, Spell Wheel, Next Spell, Previous Spell (debug level {})", Settings.debugLevel);
        } catch (Throwable t) {
            keysOk = false;
            LOG.warn("Could not register Controllable bindings for Iron's Spells", t);
        }
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (CAST == null) return;
        boolean start = event.phase == TickEvent.Phase.START;
        boolean inGame = !Mc.screenOpen();

        if (start) {
            if (!conflictsChecked) {
                conflictsChecked = true;
                yieldDefaultConflicts();
            }

            if (keysOk) {
                try {
                    castWas  = mirror(CAST,  inGame, castWas,  KeyMappings.SPELLBOOK_CAST_ACTIVE_KEYMAP);
                    wheelWas = mirror(WHEEL, inGame, wheelWas, KeyMappings.SPELL_WHEEL_KEYMAP);
                } catch (Throwable t) {
                    keysOk = false;
                    LOG.warn("Iron's key mappings changed; controller cast / wheel buttons disabled", t);
                }
            }
        }

        // AFTER our buttons have pressed Iron's keys, and in both phases (Controllable may register
        // a key adapter press between START and END): Iron's checks its keys in both phases, and
        // this must run before Iron's handler so its mouse release isn't blocked.
        if (wheelOk) {
            try {
                event_isStart = start;
                letWheelReleaseMouse();
            } catch (Throwable t) {
                wheelOk = false;
                LOG.warn("Could not prepare the mouse for the spell wheel; controller wheel disabled", t);
            }
        }

        if (!start) return;

        if (scrollOk) {
            try {
                boolean next = inGame && NEXT_SPELL.isButtonDown();
                boolean prev = inGame && PREV_SPELL.isButtonDown();
                // Iron's handler subtracts the scroll amount from the index: -1 = next, +1 = previous.
                if (next && !nextWas) cycleSpell(1);
                if (prev && !prevWas) cycleSpell(-1);
                nextWas = next;
                prevWas = prev;
            } catch (Throwable t) {
                scrollOk = false;
                LOG.warn("Iron's spell scrolling changed; next/previous spell buttons disabled", t);
            }
        }

        if (wheelOk) {
            try {
                updateWheelCursor();
            } catch (Throwable t) {
                wheelOk = false;
                LOG.warn("Iron's spell wheel changed; right-stick wheel selection disabled", t);
            }
        }
    }

    private static boolean conflictsChecked;
    private static boolean wheelKeyWas;
    private static int wheelOpenTicks;
    private static int wheelKeyHeldTicks;
    private static boolean event_isStart;

    /**
     * Iron's opens the wheel by releasing the mouse, and closes it again on the next frame if
     * the mouse is still grabbed. Controllable blocks mouse release while the controller is
     * "in use" (any controller input in the last moments). So right before Iron's handles a
     * held wheel key, clear Controllable's in-use flag; the next controller input sets it again.
     */
    private static void letWheelReleaseMouse() {
        boolean keyDown = Mc.isDown(KeyMappings.SPELL_WHEEL_KEYMAP);
        boolean pressedNow = keyDown && !wheelKeyWas;
        wheelKeyWas = keyDown;
        if (pressedNow) wheelKeyHeldTicks = 0;
        if (!keyDown || wheelActive()) {
            if (pressedNow && Settings.full()) LOG.info("Spell wheel key pressed (wheel already open)");
            return;
        }
        if (event_isStart && ++wheelKeyHeldTicks == 3 && Settings.light()) {
            LOG.warn("Spell wheel key has been held for 3 ticks but the wheel is not open (spells equipped? menu open: {}, mouse grabbed: {})",
                    Mc.screenOpen(), Mc.mouseGrabbed());
        }

        ControllerInput input = Controllable.getInput();
        boolean inUse = input != null && input.isControllerInUse();
        if (inUse) {
            // Called twice: the first call may only clear Controllable's one-shot "preventReset" flag.
            input.resetLastUse();
            input.resetLastUse();
        }
        if (pressedNow && Settings.full()) {
            LOG.info("Spell wheel key pressed (controller in use: {}, cleared: {})",
                    inUse, inUse && !input.isControllerInUse());
        }
    }

    /**
     * Controllable disables EVERY binding on a button when two share it in the same context.
     * If one of our bindings is still on its default button and collides with something the
     * player already set up (e.g. a key adapter for Iron's own Spell Wheel key), our binding
     * steps aside so the player's existing setup keeps working. Runs after Controllable has
     * loaded the saved bindings, so it sees the player's real setup.
     */
    private static void yieldDefaultConflicts() {
        try {
            boolean changed = false;
            for (ButtonBinding b : new ButtonBinding[]{CAST, WHEEL, NEXT_SPELL, PREV_SPELL}) {
                if (b.getButton() != -1 && b.isDefault() && b.isConflictingContext()) {
                    if (Settings.light()) LOG.info("Unbinding default '{}' because that button is already used by another binding", b.getDescription());
                    b.setButton(-1);
                    changed = true;
                }
            }
            if (changed) BindingRegistry.getInstance().resetBindingHash();
        } catch (Throwable t) {
            LOG.warn("Could not check controller binding conflicts", t);
        }
    }

    /** Step through the spells, wrapping around at the ends (Iron's own scrolling stops there). */
    private static void cycleSpell(int step) {
        SpellSelectionManager ssm = ClientMagicData.getSpellSelectionManager();
        if (ssm == null || ssm.getSpellCount() <= 0) return;
        int size = ssm.getAllSpells().size();
        if (size <= 0) return;
        int current = Math.max(0, ssm.getSelectionIndex());
        ssm.makeSelection(Math.floorMod(current + step, size));
    }

    /** Press / release one of Iron's key mappings on our button's edges only, so the keyboard still works. */
    private static boolean mirror(ButtonBinding binding, boolean inGame, boolean was, KeyMapping target) {
        boolean down = inGame && binding.isButtonDown();
        if (down != was) Mc.setDown(target, down);
        return down;
    }

    static boolean wheelActive() {
        if (!wheelOk) return false;
        try {
            SpellWheelOverlay w = SpellWheelOverlay.instance;
            return w != null && w.active;
        } catch (Throwable t) {
            wheelOk = false;
            return false;
        }
    }

    private static void updateWheelCursor() {
        boolean active = wheelActive();
        if (!active) {
            if (wheelWasActive) {
                if (wheelOpenTicks <= 1 && Settings.light()) {
                    LOG.warn("Spell wheel closed right after opening (mouse grabbed: {}, menu open: {})",
                            Mc.mouseGrabbed(), Mc.screenOpen());
                } else if (Settings.full()) {
                    LOG.info("Spell wheel closed");
                }
                restoreCursor();
            }
            wheelOpenTicks = 0;
            wheelWasActive = false;
            stickLogged = false;
            return;
        }
        if (!wheelWasActive && Settings.full()) LOG.info("Spell wheel opened");
        wheelWasActive = true;
        wheelOpenTicks++;

        Controller controller = Controllable.getController();
        ControllerInput input = Controllable.getInput();
        if (controller == null || input == null) return;

        float x = controller.getRThumbStickXValue();
        float y = controller.getRThumbStickYValue();
        double mag = Math.sqrt(x * x + y * y);
        // Stick near centre: keep whatever is highlighted, so letting go of the stick
        // before letting go of the wheel button still picks that spell.
        if (mag < STICK_THRESHOLD) return;

        if (!stickLogged && Settings.full()) {
            stickLogged = true;
            LOG.info("Right stick aiming the spell wheel (x={}, y={})", x, y);
        }
        long handle = Mc.windowHandle();
        if (!cursorHidden) {
            GLFW.glfwSetInputMode(handle, GLFW_CURSOR, GLFW_CURSOR_HIDDEN);
            cursorHidden = true;
        }

        double w = Mc.screenWidth(), h = Mc.screenHeight();
        // Iron's ignores the cursor within 65 px of the centre; stay well outside that.
        double radius = Math.max(120.0, Math.min(w, h) * 0.3);
        GLFW.glfwSetCursorPos(handle, w * 0.5 + x / mag * radius, h * 0.5 + y / mag * radius);
    }

    private static void restoreCursor() {
        if (!cursorHidden) return;
        cursorHidden = false;
        // If the game re-grabbed the mouse it already set its own cursor mode; leave that alone.
        if (!Mc.mouseGrabbed()) {
            GLFW.glfwSetInputMode(Mc.windowHandle(), GLFW_CURSOR, GLFW_CURSOR_NORMAL);
        }
    }
}
