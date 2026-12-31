# Feature audit, 2.0.0-beta.1

## Tested
The user has opened an early build in game and seen the menu. Nothing added since then is confirmed
to compile or run: the development environment cannot download Minecraft or Fabric.
Only a Java syntax check and JSON checks were run.

## Present in the source (99 modules, unverified)
- **Combat:** Target HUD, Armor Status, CPS Counter, Item Cooldowns, ArmorPlus, Combo Counter, Hit Distance, Combat Timer, Low Health Warning, Shield Status, Custom Hitboxes, Fight Report, Smooth Zoom, Custom FOV, Low Fire, Low Shield, No Hurt Camera, Hit Marker
- **Crystal PvP:** Totem Counter, Crystal Counter, Totem Warning, Combat Resources, Nearby Crystals, CrystalRange, SurroundHUD, ObsidianCounter
- **Movement:** Toggle Sprint, Speed Display, Direction HUD, Coordinates, SprintHUD, FallDistance, JumpStats, MovementTimer, ElytraHUD, Vertical Speed
- **Player:** PlayerInfo, RotationHUD, FoodHUD, HealthHUD, ExperienceHUD, DurabilityViewer, Death Counter, Shift Drag, Playtime, Held Item Info, Death Point
- **Visuals:** Totem Animation, Hand Glow, China Hat, Movement Trails, Jump Circles, Hit Particles, Custom Particles, Custom Crosshair, Fullbright, Loot Beams, View Model, Item Height, Free Look, Own Name Tag, Scoreboard Size, Hide Scoreboard, Hide Effect Icons, Block Highlight, Small Items
- **Highlights:** Item Highlight, Crystal Highlight, Projectile Highlight
- **World:** WorldTime, WeatherInfo, DayCounter, LightLevel, ChunkInfo, Coordinate Converter, Block Information, Entity Information, Waypoints
- **HUD:** FPS Display, Ping Display, Clock, Server Info, Biome Display, Potion Effects, Keystrokes, GapHUD, PearlHUD, PotionCounter, Watermark, ActiveModules, InventoryHUD, Armor Bar
- **Misc:** MemoryMonitor, FrameTimeHUD, Smooth Scroll, Tooltips, Reconnect Button, Command Keys, Main Menu

Also: HUD editor, profiles, per-module keys, colours and size, command keys, waypoints,
custom title and loading screens.

## Reported problems, fix not yet confirmed
- Jagged menu text.
- Search bar not accepting input.

## Missing from the 2.0 request
- Draggable or resizable category panels, open/close and toggle animations, animated menu background.
- Dropdowns, search suggestions, tooltips, keyboard navigation, dashboard.
- HUD editor: snap to grid, alignment guides, border, shadow, font and per-element opacity, presets.
- Config import/export, animation and performance settings pages.
- Interface sounds.
- Minimap, custom sky/fog/world colours, custom chat, tab list and boss bar, item physics,
  glint colour, screenshot manager, skin preview.
- Code still needs splitting into packages; Modules.java and ClickGuiScreen.java are too large.

## Left out on purpose
- See-through ESP, tracers, hitbox or reach expansion: these are cheats.
- Built-in voice chat: needs a server side. Use Simple Voice Chat.
- Our own account login: the bundled In-Game Account Switcher handles sign-in instead.

## Next
1. Get a clean build and fix whatever the log shows.
2. Confirm the title screen, loading screen, effects and Shift Drag in game.
3. Menu animations and background, then HUD editor snapping and presets.
