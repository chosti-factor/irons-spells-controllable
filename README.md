# Iron's & Controllable Compatibility Layer

Controller support for [Iron's Spells 'n Spellbooks](https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks) through [Controllable](https://www.curseforge.com/minecraft/mc-mods/controllable). Client-side only.

Built for Minecraft 1.20.1, Forge 47.4.x, Iron's Spells 3.16.1 and Controllable 0.21.9.

## Features

- **Cast Spell** (default: B) presses Iron's cast key, including hold-to-cast spells.
- **Spell Wheel** (default: D-pad left, hold) opens Iron's spell wheel. Aim at a spell with the right stick, then release the button to select it. The camera doesn't turn while the wheel is open.
- **Next / Previous Spell** (unassigned by default) cycle through your spells and wrap around at the ends.

All buttons can be changed in Controllable's binding settings under "Iron's Spells".

Controllable disables every binding on a button when two bindings share it. If one of this mod's buttons is still on its default and that button is already in use, the mod unbinds its own button so your existing setup keeps working.

## Settings

`config/ironscontrollable.ini` is created on first launch. Changes take effect the next time Minecraft starts.

```ini
[Debug]
; 0 = off: only warnings when something breaks (these are always logged)
; 1 = light: startup summary and binding-conflict notes
; 2 = full: every spell wheel press, open, close and right-stick aim
level=0
```

On startup the mod announces itself in `latest.log` and on Forge's loading screen.

## How it works

- The mod's buttons press Iron's own key mappings, so Iron's normal casting and wheel logic runs unchanged.
- Iron's wheel picks a spell from the mouse cursor's angle around the screen centre. While the wheel is open, the right stick moves the real cursor in that direction.
- Controllable blocks mouse release while the controller is in use, which would close the wheel immediately. Right before Iron's opens the wheel, the mod clears Controllable's "in use" flag.
- If an update to Iron's or Controllable changes something the mod relies on, that one feature switches itself off and logs a warning instead of crashing. Look for `IronsControllable` in `latest.log`.

## Building

The mod is compiled with plain `javac` (JDK 17+) against small stand-in classes in `stubs/`, using Minecraft's SRG names, so no ForgeGradle setup is needed.

1. Put these jars in `libs/` (not included in this repository): Iron's Spells 'n Spellbooks, Controllable and Framework, matching your versions.
2. Run `./build.sh`. The jar is written to `build/`.

A compile error after updating the jars means one of the mods changed an API this mod uses.

## License

MIT. See [LICENSE](LICENSE).
