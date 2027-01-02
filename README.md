# Rexcess1ve 2.0.0-beta.1

**Ultimate PvP client in blood red.** A clean, fully customisable HUD, smooth zoom, low fire and shield,
extended FOV, crystal PvP info and cosmetic effects, all from one menu on Right Shift.

Minecraft 1.21.11, Fabric, Java 21.

**Status: not yet compiled or tested in game.** The first build may show errors.

## Get the JAR
1. Upload the contents of this folder, including `.github`, to a GitHub repository.
2. Open **Actions**, open the run, download `rexcess1ve-jar` and use `rexcess1ve-2.0.0-beta.1.jar`.

Or build locally with JDK 21: `./gradlew build`.

## Install
Install Fabric Loader 0.18.1 or newer, then put Fabric API and the Rexcess1ve JAR in `mods`.

## Controls
- Right Shift opens the menu (changeable under Settings).
- Left-click a card to toggle it, right-click for its settings.
- Smooth Zoom: turn it on, then hold C (changeable).
- Settings: menu key, size, colour, transparency, glow, HUD editor, profiles, FOV.

## Modules (99)
- **Combat:** Target HUD, Armor Status, CPS Counter, Item Cooldowns, ArmorPlus, Combo Counter, Hit Distance, Combat Timer, Low Health Warning, Shield Status, Custom Hitboxes, Fight Report, Smooth Zoom, Custom FOV, Low Fire, Low Shield, No Hurt Camera, Hit Marker
- **Crystal PvP:** Totem Counter, Crystal Counter, Totem Warning, Combat Resources, Nearby Crystals, CrystalRange, SurroundHUD, ObsidianCounter
- **Movement:** Toggle Sprint, Speed Display, Direction HUD, Coordinates, SprintHUD, FallDistance, JumpStats, MovementTimer, ElytraHUD, Vertical Speed
- **Player:** PlayerInfo, RotationHUD, FoodHUD, HealthHUD, ExperienceHUD, DurabilityViewer, Death Counter, Shift Drag, Playtime, Held Item Info, Death Point
- **Visuals:** Totem Animation, Hand Glow, China Hat, Movement Trails, Jump Circles, Hit Particles, Custom Particles, Custom Crosshair, Fullbright, Loot Beams, View Model, Item Height, Free Look, Own Name Tag, Scoreboard Size, Hide Scoreboard, Hide Effect Icons, Block Highlight, Small Items
- **Highlights:** Item Highlight, Crystal Highlight, Projectile Highlight
- **World:** WorldTime, WeatherInfo, DayCounter, LightLevel, ChunkInfo, Coordinate Converter, Block Information, Entity Information, Waypoints
- **HUD:** FPS Display, Ping Display, Clock, Server Info, Biome Display, Potion Effects, Keystrokes, GapHUD, PearlHUD, PotionCounter, Watermark, ActiveModules, InventoryHUD, Armor Bar
- **Misc:** MemoryMonitor, FrameTimeHUD, Smooth Scroll, Tooltips, Reconnect Button, Command Keys, Main Menu

## Notes
- Smooth Scroll covers vanilla lists. Fight Report appears for 10 seconds, 15 seconds after a fight.
- Voice chat is not built in. Install Simple Voice Chat; the server needs it too.
- Command Keys: `/ck add /spawn`, then press a key. `/ck list`, `/ck remove 1`.
- Waypoints: `/wp add name`, `/wp remove name`, `/wp clear`.
- Free Look: enable it, then hold Left Alt. Some servers ban it.
- Resource packs: Settings > Resource packs.
- The title screen can be turned off under Misc > Main Menu.
- Totem Animation replaces the vanilla pop; move it in the HUD editor.
- Click trainer: Settings > Click trainer.
- ArmorPlus is built in (`/ap on`, `/ap off`). Remove the separate ArmorPlus JAR from `mods`.
- China Hat (third person), trails, jump circles, hit particles and hitboxes are drawn as smooth shapes,
  hidden behind blocks. Custom Particles and highlights use Minecraft particles.
- Custom Hitboxes only changes the outline, not the size of anything, and skips invisible entities.
- Shift Drag covers the shift-and-drag part of Mouse Tweaks. For the rest, install Mouse Tweaks.
- In-Game Account Switcher by VidTu (LGPL-3.0-or-later) is bundled; it is packed inside this mod. Source: https://modrinth.com/mod/in-game-account-switcher
- Highlights only mark things in your line of sight.
- Chunk borders and hitboxes are built into Minecraft: F3+G and F3+B.
- Not included: Hand Transparency, see-through ESP.
- Settings are saved in `config/rexcess1ve/`. The internal mod id stays `sevenix`.
- Some servers restrict FOV changes, zoom, HUD mods or Toggle Sprint. Check the rules first.

Font: Poppins, SIL Open Font License 1.1 (see `licenses/`).

## Built-in texture packs

- Mini Tools and Full Grass: made for this client.
- Blood Trail by Jec, included unchanged under CC BY-NC-SA 4.0 (converted to 1.21.11 by packsmc.com).
  Its licence and credits are in `src/main/resources/resourcepacks/blood_trail/`.
