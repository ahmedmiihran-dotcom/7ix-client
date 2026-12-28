# Rexcess1ve 1.0.0

**Ultimate PvP client in blood red.** A clean, fully customisable HUD, smooth zoom, low fire and shield,
extended FOV, crystal PvP info and cosmetic effects, all from one menu on Right Shift.

Minecraft 1.21.11, Fabric, Java 21.

**Status: not yet compiled or tested in game.** The first build may show errors.

## Get the JAR
1. Upload the contents of this folder, including `.github`, to a GitHub repository.
2. Open **Actions**, open the run, download `rexcess1ve-jar` and use `rexcess1ve-1.0.0.jar`.

Or build locally with JDK 21: `./gradlew build`.

## Install
Install Fabric Loader 0.18.1 or newer, then put Fabric API and the Rexcess1ve JAR in `mods`.

## Controls
- Right Shift opens the menu (changeable under Settings).
- Left-click a card to toggle it, right-click for its settings.
- Smooth Zoom: turn it on, then hold C (changeable).
- Settings: menu key, size, colour, transparency, glow, HUD editor, profiles, FOV.

## Modules (79)
- **Combat:** Hit Marker, Target HUD, Armor Status, CPS Counter, ArmorPlus, Smooth Zoom, Custom FOV, Low Fire, Low Shield, No Hurt Camera
- **Crystal PvP:** Totem Counter, Crystal Counter, Totem Warning, Combat Resources, Nearby Crystals, CrystalRange, SurroundHUD, ObsidianCounter
- **Movement:** Toggle Sprint, Speed Display, Direction HUD, Coordinates, SprintHUD, FallDistance, JumpStats, MovementTimer, ElytraHUD
- **Player:** Playtime, Held Item Info, Death Point, PlayerInfo, RotationHUD, FoodHUD, HealthHUD, ExperienceHUD, DurabilityViewer
- **Visuals:** Custom Crosshair, Fullbright, Loot Beams, View Model, Item Height, Free Look, Own Name Tag, Scoreboard Size, Hide Scoreboard, Hide Effect Icons, Totem Animation, Hand Glow, China Hat, Movement Trails, Jump Circles, Custom Particles
- **ESP:** Item Highlight, Crystal Highlight, Projectile Highlight
- **World:** Waypoints, WorldTime, WeatherInfo, DayCounter, LightLevel, ChunkInfo
- **HUD:** FPS Display, Ping Display, Clock, Server Info, Biome Display, Potion Effects, Keystrokes, GapHUD, PearlHUD, PotionCounter, Watermark, ActiveModules, InventoryHUD
- **Misc:** Tooltips, Reconnect Button, MemoryMonitor, FrameTimeHUD

## Notes
- Waypoints: `/wp add name`, `/wp remove name`, `/wp clear`.
- Free Look: enable it, then hold Left Alt. Some servers ban it.
- Resource packs: Settings > Resource packs.
- Block overlay is not included yet.
- Totem Animation replaces the vanilla pop; move it in the HUD editor.
- Click trainer: Settings > Click trainer.
- ArmorPlus is built in (`/ap on`, `/ap off`). Remove the separate ArmorPlus JAR from `mods`.
- China Hat, trails, jump circles, particles and highlights are drawn with Minecraft particles.
  China Hat shows in third person.
- Highlights only mark things in your line of sight.
- Chunk borders and hitboxes are built into Minecraft: F3+G and F3+B.
- Not included: Hand Transparency, see-through ESP.
- Settings are saved in `config/rexcess1ve/`. The internal mod id stays `sevenix`.
- Some servers restrict FOV changes, zoom, HUD mods or Toggle Sprint. Check the rules first.

Font: Poppins, SIL Open Font License 1.1 (see `licenses/`).


## Rexcess1ve custom menu artwork

- Loading screen artwork: `src/main/resources/assets/sevenix/textures/gui/loading.png`
  - Used by `SplashOverlayMixin`; the progress bar is drawn dynamically over the artwork.
- Main-menu background artwork: `src/main/resources/assets/sevenix/textures/gui/title_background.png`
  - Added from the supplied Singleplayer / Multiplayer / Realms reference image for the title-screen design.
  - This is an artwork asset; the existing project does not yet contain a title-screen mixin that replaces Minecraft's panorama with it.
