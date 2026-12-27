# Rexcess1ve 1.0.0 (ULTIMATE PVP CLIENT)

Client-side Fabric mod for Minecraft 1.21.11, Java 21.

**Status: not yet compiled or tested in game.** The first build may show errors.

## Get the JAR without installing anything
1. Create a GitHub repository.
2. Upload the contents of this folder, including the hidden `.github` folder.
   If the web upload skips it, use "Add file > Create new file", name it
   `.github/workflows/build.yml` and paste the file's contents.
3. Open the **Actions** tab, open the run, and download `rexcess1ve-jar`.
   Use `rexcess1ve-1.0.0.jar` (not a `-sources` JAR).

To build locally instead (JDK 21): `./gradlew build` (Windows: `gradlew.bat build`).

## Install
1. Install Fabric Loader 0.18.1 or newer for Minecraft 1.21.11.
2. Put Fabric API for 1.21.11 and the Rexcess1ve JAR in your `mods` folder.

## Controls
- Right Shift: open or close the menu. Type to search.
- Left-click a module card: on/off. Right-click: settings (key, size, text color, background color, rainbow, reset).
- Icons on the left pick a category; `+` opens the HUD editor.
- D, C, P on the right switch profiles.
- In the HUD editor, drag to move and scroll to resize.

## Modules (47)
- Combat: Target HUD, Armor Status, CPS Counter, ArmorPlus
- Crystal Pvp: Totem Counter, Crystal Counter, Totem Warning, Combat Resources, Nearby Crystals, CrystalRange, SurroundHUD, ObsidianCounter
- Movement: Toggle Sprint, Speed Display, Direction HUD, Coordinates, SprintHUD, FallDistance, JumpStats, MovementTimer, ElytraHUD
- Hud: FPS Display, Ping Display, Clock, Server Info, Biome Display, Potion Effects, Keystrokes, GapHUD, PearlHUD, PotionCounter, Watermark, ActiveModules, InventoryHUD
- Player: PlayerInfo, RotationHUD, FoodHUD, HealthHUD, ExperienceHUD, DurabilityViewer
- World: WorldTime, WeatherInfo, DayCounter, LightLevel, ChunkInfo
- Misc: MemoryMonitor, FrameTimeHUD

## Configuration
Profiles `default`, `crystal` and `practice` are saved as JSON in `config/rexcess1ve/` (old `config/7ix/` profiles are copied over).
To export or import one, copy its file while the game is closed. Example entry:

```json
{ "fps": { "enabled": true, "key": -1, "x": 5, "y": 5,
           "scale": 1.0, "color": -659216, "background": true } }
```

## Not in this version
Most of the rest of the 120-module list, including world rendering, damage
prediction, chat tools, inventory automation, main menu, loading screens and
notifications. Through-wall highlighting (ESP, tracers, chams) is not planned.

The mod id (`sevenix`) and Java package are unchanged for compatibility.

Some servers restrict HUD mods or Toggle Sprint. Check the rules first.
