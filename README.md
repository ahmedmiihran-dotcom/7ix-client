# 7ix Client 1.0.0 (Ultimate PvP Edition)

Client-side Fabric mod for Minecraft 1.21.11, Java 21.

**Status: not yet compiled or tested in game.** The first build may show errors.

## Get the JAR without installing anything
1. Create a GitHub repository.
2. Upload the contents of this folder, including the hidden `.github` folder.
   If the web upload skips it, use "Add file > Create new file", name it
   `.github/workflows/build.yml` and paste the file's contents.
3. Open the **Actions** tab, open the run, and download `7ix-client-jar`.
   Use `7ix-client-1.0.0.jar` (not a `-sources` JAR).

To build locally instead (JDK 21): `./gradlew build` (Windows: `gradlew.bat build`).

## Install
1. Install Fabric Loader 0.18.1 or newer for Minecraft 1.21.11.
2. Put Fabric API for 1.21.11 and the 7ix JAR in your `mods` folder.

## Controls
- Right Shift: open or close the menu. Type to search.
- Left-click a module: on/off. Right-click: key, background, color, reset.
- Edit HUD: drag to move, scroll to resize. Only enabled modules appear.

## Modules (18)
- Combat: Target HUD, Armor Status, CPS Counter
- Crystal PvP: Totem Counter, Crystal Counter, Totem Warning, Combat Resources
- Movement: Toggle Sprint, Speed Display, Direction HUD, Coordinates
- HUD: FPS, Ping, Clock, Server Info, Biome, Potion Effects, Keystrokes

## Configuration
Profiles `default`, `crystal` and `practice` are saved as JSON in `config/7ix/`.
To export or import one, copy its file while the game is closed. Example entry:

```json
{ "fps": { "enabled": true, "key": -1, "x": 5, "y": 5,
           "scale": 1.0, "color": -659216, "background": true } }
```

## Not in this version
World rendering (crystal/range/blast overlays, hole detection), damage
calculators, combat statistics, visual tweaks (crosshair, sky, fog, name tags),
automation (sorting, refill, auto eat/armor/tool), custom main menu, startup
screen, sounds, notifications, commands, profile rename/delete, GUI scale
slider and separate font size.

Some servers restrict HUD mods or Toggle Sprint. Check the rules first.
