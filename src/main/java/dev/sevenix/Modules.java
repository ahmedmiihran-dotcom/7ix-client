package dev.sevenix;

import static dev.sevenix.Module.Category.COMBAT;
import static dev.sevenix.Module.Category.CRYSTAL_PVP;
import static dev.sevenix.Module.Category.HUD;
import static dev.sevenix.Module.Category.MOVEMENT;
import static dev.sevenix.Module.Category.VISUAL;
import static dev.sevenix.Module.Category.ESP;
import static dev.sevenix.Module.Category.WORLD;
import static dev.sevenix.Module.Category.PLAYER;
import static dev.sevenix.Module.Category.MISC;

import java.awt.Color;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.lwjgl.glfw.GLFW;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ArrayDeque<Long> leftClicks = new ArrayDeque<>();
    private static final ArrayDeque<Long> rightClicks = new ArrayDeque<>();
    private static boolean leftDown;
    private static boolean rightDown;
    private static double lastX;
    private static double lastZ;
    private static double speed;
    private static Module toggleSprint;

    private Modules() {}

    public static void init() {
        ALL.add(Module.hud("target", "Target HUD", COMBAT, "Health of the entity under your crosshair", 200, 150, Modules::target));
        ALL.add(Module.hud("armor", "Armor Status", COMBAT, "Armor pieces and durability left", 5, 120, Modules::armor));
        ALL.add(Module.text("cps", "CPS Counter", COMBAT, "Left and right clicks per second", 5, 20,
                c -> List.of("CPS " + leftClicks.size() + " | " + rightClicks.size())));

        ALL.add(Module.text("totems", "Totem Counter", CRYSTAL_PVP, "Totems in your inventory", 5, 200,
                c -> List.of("Totems " + count(c, Items.TOTEM_OF_UNDYING))));
        ALL.add(Module.text("crystals", "Crystal Counter", CRYSTAL_PVP, "End crystals in your inventory", 5, 215,
                c -> List.of("Crystals " + count(c, Items.END_CRYSTAL))));
        ALL.add(Module.text("totemwarn", "Totem Warning", CRYSTAL_PVP, "Warns when your off hand has no totem", 180, 60,
                c -> c.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)
                        ? List.of() : List.of("NO TOTEM IN OFF HAND")));
        ALL.add(Module.text("resources", "Combat Resources", CRYSTAL_PVP, "Obsidian, anchors, glowstone and apples", 5, 230,
                c -> List.of("Obsidian " + count(c, Items.OBSIDIAN),
                        "Anchors " + count(c, Items.RESPAWN_ANCHOR),
                        "Glowstone " + count(c, Items.GLOWSTONE),
                        "Gapples " + count(c, Items.GOLDEN_APPLE))));

        toggleSprint = Module.toggleOnly("togglesprint", "Toggle Sprint", MOVEMENT, "Holds the sprint key for you");
        ALL.add(toggleSprint);
        ALL.add(Module.text("speed", "Speed Display", MOVEMENT, "Horizontal speed in blocks per second", 5, 50,
                c -> List.of(String.format(Locale.ROOT, "Speed %.2f b/s", speed))));
        ALL.add(Module.text("direction", "Direction HUD", MOVEMENT, "The way you are facing", 5, 65,
                c -> List.of("Facing " + c.player.getHorizontalFacing().asString().toUpperCase(Locale.ROOT))));
        ALL.add(Module.text("coords", "Coordinates", MOVEMENT, "Your block position", 5, 80,
                c -> List.of("XYZ " + c.player.getBlockPos().toShortString())));

        ALL.add(Module.text("fps", "FPS Display", HUD, "Frames per second", 5, 5,
                c -> List.of("FPS " + c.getCurrentFps())));
        ALL.add(Module.text("ping", "Ping Display", HUD, "Latency reported by the server", 5, 35,
                Modules::ping));
        ALL.add(Module.text("clock", "Clock", HUD, "Your local time", 120, 5,
                c -> List.of(LocalTime.now().format(CLOCK))));
        ALL.add(Module.text("server", "Server Info", HUD, "Current server address", 180, 5,
                c -> List.of(c.getCurrentServerEntry() == null ? "Singleplayer" : c.getCurrentServerEntry().address)));
        ALL.add(Module.text("biome", "Biome Display", HUD, "Biome you are standing in", 5, 95,
                c -> List.of("Biome " + c.world.getBiome(c.player.getBlockPos()).getKey()
                        .map(k -> k.getValue().getPath()).orElse("unknown"))));
        ALL.add(Module.hud("potions", "Potion Effects", HUD, "Active effects and time left", 300, 40, Modules::potions));
        ALL.add(Module.hud("cooldowns", "Item Cooldowns", COMBAT, "Pearls and other items on cooldown", 200, 180,
                Modules::cooldowns));
        ALL.add(Module.hud("keys", "Keystrokes", HUD, "WASD, jump and mouse buttons", 300, 120, Modules::keystrokes));
        initExtras();
        initEffects();
        initMore();
        initLatest();
        initOverhaul();
    }

    private static int nextSlot;
    private static long movingTicks;
    private static int jumps;
    private static boolean wasOnGround = true;
    private static long lastFrame;
    private static double frameMs;

    private static void add(String id, String name, Module.Category category, String description,
                            Function<MinecraftClient, List<String>> lines) {
        int slot = nextSlot++;
        ALL.add(Module.text(id, name, category, description,
                90 + (slot % 3) * 110, 20 + (slot / 3) * 18, lines));
    }

    private static String format(String pattern, Object... values) {
        return String.format(Locale.ROOT, pattern, values);
    }

    private static void initExtras() {
        add("armorwarn", "ArmorPlus", COMBAT, "Alerts for low armor and last totem",
                c -> ArmorAlert.armorLow(c) ? List.of("LOW ARMOR DURABILITY") : List.of());
        add("nearcrystals", "Nearby Crystals", CRYSTAL_PVP, "End crystals within 12 blocks",
                c -> List.of("Nearby crystals " + crystalsNear(c).size()));
        add("crystalrange", "CrystalRange", CRYSTAL_PVP, "Distance to the closest crystal", c -> {
            double best = Double.MAX_VALUE;
            for (EndCrystalEntity e : crystalsNear(c)) best = Math.min(best, c.player.distanceTo(e));
            return List.of(best == Double.MAX_VALUE ? "Crystal -" : format("Crystal %.1f m", best));
        });
        add("surround", "SurroundHUD", CRYSTAL_PVP, "Blast-proof blocks around your feet", c -> {
            int safe = 0;
            for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                BlockPos pos = c.player.getBlockPos().offset(d);
                if (c.world.getBlockState(pos).isOf(Blocks.OBSIDIAN)
                        || c.world.getBlockState(pos).isOf(Blocks.BEDROCK)) safe++;
            }
            return List.of("Surround " + safe + "/4");
        });
        add("obsidian", "ObsidianCounter", CRYSTAL_PVP, "Obsidian in your inventory",
                c -> List.of("Obsidian " + count(c, Items.OBSIDIAN)));
        add("sprinthud", "SprintHUD", MOVEMENT, "Shows whether you are sprinting",
                c -> List.of(c.player.isSprinting() ? "Sprinting" : "Walking"));
        add("falldistance", "FallDistance", MOVEMENT, "Blocks fallen so far",
                c -> List.of(format("Fall %.1f", (double) c.player.fallDistance)));
        add("jumps", "JumpStats", MOVEMENT, "Jumps this session", c -> List.of("Jumps " + jumps));
        add("movetimer", "MovementTimer", MOVEMENT, "Time spent moving", c -> {
            long s = movingTicks / 20;
            return List.of(format("Moving %d:%02d", s / 60, s % 60));
        });
        add("elytra", "ElytraHUD", MOVEMENT, "Gliding state and elytra durability", c -> {
            ItemStack s = c.player.getEquippedStack(EquipmentSlot.CHEST);
            if (!s.isOf(Items.ELYTRA)) return List.of();
            return List.of((c.player.isGliding() ? "Gliding " : "Elytra ") + (s.getMaxDamage() - s.getDamage()));
        });
        add("playerinfo", "PlayerInfo", PLAYER, "Your player name",
                c -> List.of(c.getSession().getUsername()));
        add("rotation", "RotationHUD", PLAYER, "Yaw and pitch", c -> List.of(format("Yaw %.1f  Pitch %.1f",
                (double) net.minecraft.util.math.MathHelper.wrapDegrees(c.player.getYaw()), (double) c.player.getPitch())));
        add("food", "FoodHUD", PLAYER, "Hunger and saturation", c -> List.of(format("Food %d  Sat %.1f",
                c.player.getHungerManager().getFoodLevel(), (double) c.player.getHungerManager().getSaturationLevel())));
        add("health", "HealthHUD", PLAYER, "Health including absorption",
                c -> List.of(format("Health %.1f", (double) (c.player.getHealth() + c.player.getAbsorptionAmount()))));
        add("xp", "ExperienceHUD", PLAYER, "Level and progress", c -> List.of("Level " + c.player.experienceLevel
                + " (" + (int) (c.player.experienceProgress * 100) + "%)"));
        add("held", "DurabilityViewer", PLAYER, "Durability of the held item", c -> {
            ItemStack s = c.player.getMainHandStack();
            return s.isDamageable() ? List.of("Held " + (s.getMaxDamage() - s.getDamage()) + "/" + s.getMaxDamage())
                    : List.of();
        });
        add("worldtime", "WorldTime", WORLD, "Minecraft time of day", c -> {
            long t = (c.world.getTimeOfDay() + 6000) % 24000;
            return List.of(format("World %02d:%02d", t / 1000, (t % 1000) * 60 / 1000));
        });
        add("weather", "WeatherInfo", WORLD, "Current weather", c -> List.of(
                c.world.isThundering() ? "Thunder" : c.world.isRaining() ? "Rain" : "Clear"));
        add("days", "DayCounter", WORLD, "Minecraft day number",
                c -> List.of("Day " + c.world.getTimeOfDay() / 24000));
        add("light", "LightLevel", WORLD, "Light level at your feet",
                c -> List.of("Light " + c.world.getLightLevel(c.player.getBlockPos())));
        add("chunk", "ChunkInfo", WORLD, "Current chunk coordinates",
                c -> List.of("Chunk " + (c.player.getBlockPos().getX() >> 4) + ", " + (c.player.getBlockPos().getZ() >> 4)));
        add("gaps", "GapHUD", HUD, "Golden apples of both kinds", c -> List.of("Gapples "
                + (count(c, Items.GOLDEN_APPLE) + count(c, Items.ENCHANTED_GOLDEN_APPLE))));
        add("pearls", "PearlHUD", HUD, "Ender pearls", c -> List.of("Pearls " + count(c, Items.ENDER_PEARL)));
        add("potioncount", "PotionCounter", HUD, "Potions of all kinds", c -> List.of("Potions "
                + (count(c, Items.POTION) + count(c, Items.SPLASH_POTION) + count(c, Items.LINGERING_POTION))));
        add("watermark", "Custom Name", HUD, "Your own name on the HUD",
                c -> List.of(get("watermark").label.isBlank() ? Module.DEFAULT_LABEL : get("watermark").label));
        add("activemodules", "ActiveModules", HUD, "Lists enabled modules",
                c -> ALL.stream().filter(m -> m.enabled && !m.id.equals("activemodules")).map(m -> m.name).toList());
        ALL.add(Module.hud("inventory", "InventoryHUD", HUD, "Preview of your inventory", 200, 200, Modules::inventory));
        add("memory", "MemoryMonitor", MISC, "Java memory in use", c -> {
            Runtime r = Runtime.getRuntime();
            return List.of("Memory " + (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " MB");
        });
        add("frametime", "FrameTimeHUD", MISC, "Smoothed time per frame",
                c -> List.of(format("Frame %.1f ms", frameMs)));
    }

    private static void initOverhaul() {
        add("combo", "Combo Counter", COMBAT, "Hits in a row without being hit", Stats::combo);
        add("hitdistance", "Hit Distance", COMBAT, "How far your last hit was", Stats::distance);
        add("combattimer", "Combat Timer", COMBAT, "Counts down after a fight", Stats::combatTimer);
        add("lowhealth", "Low Health Warning", COMBAT, "Warns at four hearts", Stats::lowHealth);
        add("shieldstatus", "Shield Status", COMBAT, "Ready, up or disabled", Stats::shield);
        add("deathcounter", "Death Counter", PLAYER, "Deaths this session", Stats::deaths);
        add("verticalspeed", "Vertical Speed", MOVEMENT, "Rise and fall speed", Stats::verticalSpeed);
        add("nethercoords", "Coordinate Converter", WORLD, "Matching Nether or Overworld spot", Stats::netherCoords);
        add("blockinfo", "Block Information", WORLD, "Block under your crosshair", Stats::blockInfo);
        add("entityinfo", "Entity Information", WORLD, "Entity under your crosshair", Stats::entityInfo);
        effect("hitboxes", "Custom Hitboxes", COMBAT, "Coloured outlines on entities you can see")
                .number("Line width", 1f, 6f, 2f, "%.0f").colored();
        effect("clienttag", "Client Name Tag", VISUAL, "Rexcess1ve badge before your name, seen by you")
                .onByDefault();
        effect("hitcolor", "Hit Colour", VISUAL, "Colour that flashes on anything taking damage")
                .colored(HitColor.VANILLA).onByDefault();
        toggleModule("smoothscroll", "Smooth Scroll", MISC, "Glides through server, world and option lists");
        ALL.add(Module.hud("fightreport", "Fight Report", COMBAT, "Summary card after each fight", 300, 120,
                Stats::report));
        toggleModule("shiftdrag", "Shift Drag", PLAYER, "Shift and drag to move many stacks");
    }

    private static List<EndCrystalEntity> crystalsNear(MinecraftClient client) {
        return client.world.getEntitiesByClass(EndCrystalEntity.class,
                client.player.getBoundingBox().expand(12), e -> true);
    }

    private static int[] inventory(DrawContext context, MinecraftClient client, Module module) {
        panel(context, module, 166, 58);
        for (int i = 0; i < 27; i++) {
            ItemStack stack = client.player.getInventory().getStack(9 + i);
            if (stack.isEmpty()) continue;
            int x = 3 + (i % 9) * 18;
            int y = 3 + (i / 9) * 18;
            context.drawItem(stack, x, y);
            context.drawStackOverlay(client.textRenderer, stack, x, y);
        }
        return new int[] {166, 58};
    }

    private static void toggleModule(String id, String name, Module.Category category, String description) {
        ALL.add(Module.toggleOnly(id, name, category, description));
    }

    private static Module effect(String id, String name, Module.Category category, String description) {
        Module module = Module.toggleOnly(id, name, category, description);
        ALL.add(module);
        return module;
    }

    private static void initEffects() {
        get("armorwarn").number("Warn below", 5f, 50f, 25f, "%.0f%%");
        effect("zoom", "Smooth Zoom", COMBAT, "Hold the key to zoom").number("Zoom level", 1.5f, 10f, 4f, "%.1fx")
                .bound(GLFW.GLFW_KEY_C);
        effect("fov", "Custom FOV", COMBAT, "Field of view beyond the vanilla limit")
                .number("Field of view", 30f, 170f, 110f, "%.0f");
        effect("lowfire", "Low Fire", COMBAT, "Lowers the burning overlay").number("Lower by", 0.05f, 0.6f, 0.3f, "%.2f");
        effect("lowshield", "Low Shield", COMBAT, "Lowers your shield").number("Lower by", 0.05f, 0.6f, 0.2f, "%.2f");
        toggleModule("nohurtcam", "No Hurt Camera", COMBAT, "Stops the camera tilting when hit");
        Module totem = Module.hud("totemanim", "Totem Animation", VISUAL,
                "Small movable totem pop", 300, 80, TotemPop::render);
        totem.usesColor = false;
        ALL.add(totem);
        toggleModule("handglow", "Hand Glow", VISUAL, "Keeps your hand and held item fully lit");
        effect("chinahat", "China Hat", VISUAL, "Cone above your head in third person")
                .number("Radius", 0.3f, 1.2f, 0.6f, "%.1f").colored();
        effect("trails", "Movement Trails", VISUAL, "Coloured trail while moving").colored();
        effect("jumpcircles", "Jump Circles", VISUAL, "Ring where you jump")
                .number("Radius", 0.4f, 2f, 0.9f, "%.1f").colored();
        effect("hitparticles", "Hit Particles", VISUAL, "Glowing sparks when you hit something")
                .number("Amount", 4f, 30f, 14f, "%.0f").colored();
        effect("particles", "Custom Particles", VISUAL, "Coloured dust around you")
                .number("Amount", 1f, 8f, 2f, "%.0f").colored();
        effect("itemhl", "Item Highlight", ESP, "Marks dropped items you can see").colored();
        effect("crystalhl", "Crystal Highlight", ESP, "Marks end crystals you can see").colored();
        effect("projectilehl", "Projectile Highlight", ESP, "Marks projectiles you can see").colored();
    }

    private static void initMore() {
        effect("hitmarker", "Hit Marker", COMBAT, "Marks the crosshair when you attack").colored();
        effect("crosshair", "Custom Crosshair", VISUAL, "Your own crosshair").number("Length", 2f, 12f, 5f, "%.0f")
                .colored();
        toggleModule("fullbright", "Fullbright", VISUAL, "See clearly in the dark");
        effect("lootbeams", "Loot Beams", VISUAL, "Beams above dropped items you can see").colored();
        effect("viewmodel", "View Model", VISUAL, "Pushes held items further away or closer")
                .number("Distance", -0.3f, 0.6f, 0.15f, "%.2f");
        effect("itemheight", "Item Height", VISUAL, "Raises or lowers held items")
                .number("Height", -0.4f, 0.4f, -0.1f, "%.2f");
        effect("freelook", "Free Look", VISUAL, "Hold the key to look around").bound(GLFW.GLFW_KEY_LEFT_ALT);
        toggleModule("ownname", "Own Name Tag", VISUAL, "Shows your name in third person");
        ALL.add(Module.hud("sidebar", "Scoreboard", HUD, "Move, resize and recolour the server scoreboard",
                -1, -1, Sidebar::render).onByDefault());
        effect("foodhighlight", "Food Highlighter", PLAYER, "Saturation and food preview on the hunger bar")
                .colored(0xFFFFD93D).onByDefault();
        toggleModule("hidescoreboard", "Hide Scoreboard", VISUAL, "Removes the scoreboard");
        toggleModule("hideeffects", "Hide Effect Icons", VISUAL, "Hides the potion icons at the top");
        toggleModule("tooltips", "Tooltips", MISC, "Adds durability to item tooltips");
        toggleModule("reconnect", "Reconnect Button", MISC, "Rejoin from the disconnect screen");
        ALL.add(Module.text("playtime", "Playtime", PLAYER, "Time played this session and in total", 400, 20,
                c -> Extras.playtime()));
        ALL.add(Module.text("helditem", "Held Item Info", PLAYER, "Name and durability of your item", 400, 50,
                Extras::heldItem));
        ALL.add(Module.text("deathpoint", "Death Point", PLAYER, "Way back to where you last died", 400, 80,
                c -> Waypoints.lines(c, true)));
        ALL.add(Module.text("waypoints", "Waypoints", WORLD, "Saved places: /wp add name", 400, 100,
                c -> Waypoints.lines(c, false)));
    }

    private static void initLatest() {
        effect("blockhl", "Block Highlight", VISUAL, "Animated outline on the block you aim at").colored();
        effect("smallitems", "Small Items", VISUAL, "Smaller items in your hands")
                .number("Size", 0.3f, 1f, 0.6f, "%.2f");
        ALL.add(Module.hud("ukuarmor", "Armor Bar", HUD, "Armor slots beside the hotbar, uku style", -1, -1,
                ArmorBar::render));
        effect("commandkeys", "Command Keys", MISC, "Run commands with a key: /ck add").onByDefault();
        effect("mainmenu", "Main Menu", MISC, "Rexcess1ve title screen").onByDefault();
    }

    public static Module get(String id) {
        for (Module module : ALL) {
            if (module.id.equals(id)) return module;
        }
        throw new IllegalArgumentException("Unknown module " + id);
    }

    public static void onDisable(Module module) {
        if (module == toggleSprint) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.options != null) client.options.sprintKey.setPressed(false);
        }
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null) return;
        double dx = client.player.getX() - lastX;
        double dz = client.player.getZ() - lastZ;
        lastX = client.player.getX();
        lastZ = client.player.getZ();
        speed = Math.sqrt(dx * dx + dz * dz) * 20.0;
        if (speed > 0.1) movingTicks++;
        boolean onGround = client.player.isOnGround();
        if (wasOnGround && !onGround && client.options.jumpKey.isPressed()) jumps++;
        wasOnGround = onGround;
        if (toggleSprint.enabled && client.currentScreen == null) {
            client.options.sprintKey.setPressed(true);
        }
    }

    /** Polled every frame so fast clicks are not lost between ticks. */
    private static void pollMouse(MinecraftClient client) {
        long window = client.getWindow().getHandle();
        boolean inGame = client.currentScreen == null;
        boolean left = inGame && GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean right = inGame && GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        long now = System.currentTimeMillis();
        if (left && !leftDown) leftClicks.add(now);
        if (right && !rightDown) rightClicks.add(now);
        leftDown = left;
        rightDown = right;
        while (!leftClicks.isEmpty() && now - leftClicks.peek() > 1000) leftClicks.poll();
        while (!rightClicks.isEmpty() && now - rightClicks.peek() > 1000) rightClicks.poll();
    }

    public static void renderHud(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) return;
        pollMouse(client);
        long frame = System.nanoTime();
        if (lastFrame != 0) frameMs += ((frame - lastFrame) / 1_000_000.0 - frameMs) * 0.05;
        lastFrame = frame;
        if (client.currentScreen instanceof HudEditorScreen) return;
        for (Module module : ALL) {
            if (module.enabled && module.renderer != null) draw(context, client, module);
        }
    }

    public static void draw(DrawContext context, MinecraftClient client, Module module) {
        boolean sidebar = module.id.equals("sidebar");
        if (module.x < 0 && sidebar) {
            // Starts against the right edge, where the game puts it.
            module.x = client.getWindow().getScaledWidth();
            module.y = client.getWindow().getScaledHeight() / 2 - 60;
        } else if (module.x < 0) {
            // Not placed yet: sit just to the right of the hotbar.
            module.x = client.getWindow().getScaledWidth() / 2 + 98;
            module.y = client.getWindow().getScaledHeight() - 22;
        }
        context.getMatrices().pushMatrix();
        context.getMatrices().translate((float) module.x, (float) module.y);
        float pixels = client.getWindow().getScaleFactor();
        float scale = Draw.fontScale(module.scale * pixels) / pixels;
        context.getMatrices().scale(scale, scale);
        int chosen = module.color;
        if (module.rainbow) {
            float hue = (System.currentTimeMillis() % 4000L) / 4000f;
            module.color = 0xFF000000 | Color.HSBtoRGB(hue, 0.75f, 1f);
        }
        Draw.family(module.font);
        int[] size = module.renderer.render(context, client, module);
        Draw.family(0);
        module.color = chosen;
        context.getMatrices().popMatrix();
        if (size[0] > 0) {
            module.width = size[0];
            module.height = size[1];
            if (sidebar) {
                // Never let a wider board run off the screen.
                int widest = client.getWindow().getScaledWidth() - (int) Math.ceil(size[0] * module.scale) - 2;
                module.x = Math.max(0, Math.min(module.x, widest));
            }
        }
    }

    static int[] drawLines(DrawContext context, MinecraftClient client, Module module, List<String> lines) {
        if (lines.isEmpty()) return new int[] {0, 0};
        int width = 0;
        for (String line : lines) width = Math.max(width, Draw.width(client.textRenderer, line));
        width += 8;
        int height = lines.size() * 10 + 4;
        panel(context, module, width, height);
        for (int i = 0; i < lines.size(); i++) {
            Draw.text(context, client.textRenderer, lines.get(i), 4, 3 + i * 10, module.color);
        }
        return new int[] {width, height};
    }

    private static void panel(DrawContext context, Module module, int width, int height) {
        if (!module.background) return;
        Draw.round(context, 0, 0, width, height, 5, module.bgColor);
    }

    private static int count(MinecraftClient client, Item item) {
        int total = 0;
        for (int i = 0; i < client.player.getInventory().size(); i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isOf(item)) total += stack.getCount();
        }
        return total;
    }

    private static List<String> ping(MinecraftClient client) {
        PlayerListEntry entry = client.getNetworkHandler() == null
                ? null : client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        return List.of("Ping " + (entry == null ? "-" : entry.getLatency() + " ms"));
    }

    private static int[] target(DrawContext context, MinecraftClient client, Module module) {
        if (!(client.targetedEntity instanceof LivingEntity living)) return new int[] {0, 0};
        float health = living.getHealth() + living.getAbsorptionAmount();
        float fraction = Math.max(0f, Math.min(1f, health / living.getMaxHealth()));
        String name = living.getName().getString();
        int width = Math.max(110, Draw.width(client.textRenderer, name) + 8);
        panel(context, module, width, 30);
        Draw.text(context, client.textRenderer, name, 4, 4, module.color);
        Draw.text(context, client.textRenderer,
                String.format(Locale.ROOT, "HP %.1f", health), 4, 15, Theme.SECONDARY_TEXT);
        context.fill(4, 25, width - 4, 27, Theme.DARK_RED);
        context.fill(4, 25, 4 + Math.round((width - 8) * fraction), 27, Theme.BLOOD);
        return new int[] {width, 30};
    }

    private static int[] armor(DrawContext context, MinecraftClient client, Module module) {
        int width = 56;
        int height = ARMOR.length * 18 + 2;
        panel(context, module, width, height);
        for (int i = 0; i < ARMOR.length; i++) {
            ItemStack stack = client.player.getEquippedStack(ARMOR[i]);
            int y = 2 + i * 18;
            if (stack.isEmpty()) {
                Draw.text(context, client.textRenderer, "-", 8, y + 4, Theme.SECONDARY_TEXT);
                continue;
            }
            context.drawItem(stack, 3, y);
            if (stack.isDamageable()) {
                int percent = 100 * (stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage();
                Draw.text(context, client.textRenderer, percent + "%", 23, y + 4,
                        percent <= 20 ? Theme.BLOOD : module.color);
            }
        }
        return new int[] {width, height};
    }

    private static int[] potions(DrawContext context, MinecraftClient client, Module module) {
        int y = 0;
        int width = 120;
        for (StatusEffectInstance effect : client.player.getStatusEffects()) {
            String name = effect.getEffectType().value().getName().getString();
            if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
            String time = "\u221e";
            boolean ending = false;
            if (!effect.isInfinite()) {
                int seconds = effect.getDuration() / 20;
                time = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
                ending = seconds < 10;
            }
            if (module.background) Draw.round(context, 0, y, width, 18, 5, module.bgColor);
            int swatch = 0xFF000000 | effect.getEffectType().value().getColor();
            Draw.round(context, 4, y + 4, 3, 10, 1, swatch);
            Draw.text(context, client.textRenderer, Draw.trim(client.textRenderer, name, 76), 12, y + 5, module.color);
            Draw.text(context, client.textRenderer, time, width - 5 - Draw.width(client.textRenderer, time), y + 5,
                    ending ? Theme.BLOOD : Theme.SECONDARY_TEXT);
            y += 20;
        }
        return new int[] {y == 0 ? 0 : width, y};
    }

    private static int[] cooldowns(DrawContext context, MinecraftClient client, Module module) {
        List<ItemStack> shown = new ArrayList<>();
        List<Float> left = new ArrayList<>();
        PlayerInventory inventory = client.player.getInventory();
        for (int slot = 0; slot <= 9; slot++) {
            ItemStack stack = slot < 9 ? inventory.getStack(slot) : client.player.getOffHandStack();
            if (stack.isEmpty() || shown.stream().anyMatch(other -> other.isOf(stack.getItem()))) continue;
            float progress = client.player.getItemCooldownManager().getCooldownProgress(stack, 0f);
            if (progress <= 0f) continue;
            shown.add(stack);
            left.add(progress);
        }
        for (int i = 0; i < shown.size(); i++) {
            int x = i * 24;
            if (module.background) Draw.round(context, x, 0, 22, 26, 5, module.bgColor);
            context.drawItem(shown.get(i), x + 3, 3);
            context.fill(x + 3, 22, x + 19, 24, 0x60000000);
            context.fill(x + 3, 22, x + 3 + Math.round(16 * left.get(i)), 24, module.color);
        }
        return new int[] {shown.size() * 24, shown.isEmpty() ? 0 : 26};
    }

    private static int[] keystrokes(DrawContext context, MinecraftClient client, Module module) {
        key(context, client, module, "W", 22, 0, 20, client.options.forwardKey.isPressed());
        key(context, client, module, "A", 0, 22, 20, client.options.leftKey.isPressed());
        key(context, client, module, "S", 22, 22, 20, client.options.backKey.isPressed());
        key(context, client, module, "D", 44, 22, 20, client.options.rightKey.isPressed());
        key(context, client, module, "LMB", 0, 44, 31, leftDown);
        key(context, client, module, "RMB", 33, 44, 31, rightDown);
        key(context, client, module, "SPACE", 0, 66, 64, client.options.jumpKey.isPressed());
        return new int[] {64, 86};
    }

    private static void key(DrawContext context, MinecraftClient client, Module module,
                            String label, int x, int y, int width, boolean down) {
        if (down || module.background) {
            int pressed = module.pressedColor != 0 ? module.pressedColor : GuiSettings.get().accent;
            Draw.round(context, x, y, width, 20, 5, down ? pressed : module.bgColor);
        }
        Draw.text(context, client.textRenderer, label,
                x + (width - Draw.width(client.textRenderer, label)) / 2, y + 6, module.color);
    }
}
