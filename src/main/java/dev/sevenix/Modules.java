package dev.sevenix;

import static dev.sevenix.Module.Category.COMBAT;
import static dev.sevenix.Module.Category.CRYSTAL_PVP;
import static dev.sevenix.Module.Category.HUD;
import static dev.sevenix.Module.Category.MOVEMENT;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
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
        ALL.add(Module.hud("keys", "Keystrokes", HUD, "WASD, jump and mouse buttons", 300, 120, Modules::keystrokes));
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
        if (client.currentScreen instanceof HudEditorScreen) return;
        for (Module module : ALL) {
            if (module.enabled && module.renderer != null) draw(context, client, module);
        }
    }

    public static void draw(DrawContext context, MinecraftClient client, Module module) {
        context.getMatrices().pushMatrix();
        context.getMatrices().translate((float) module.x, (float) module.y);
        context.getMatrices().scale(module.scale, module.scale);
        int[] size = module.renderer.render(context, client, module);
        context.getMatrices().popMatrix();
        if (size[0] > 0) {
            module.width = size[0];
            module.height = size[1];
        }
    }

    static int[] drawLines(DrawContext context, MinecraftClient client, Module module, List<String> lines) {
        if (lines.isEmpty()) return new int[] {0, 0};
        int width = 0;
        for (String line : lines) width = Math.max(width, client.textRenderer.getWidth(line));
        width += 8;
        int height = lines.size() * 10 + 4;
        panel(context, module, width, height);
        for (int i = 0; i < lines.size(); i++) {
            context.drawTextWithShadow(client.textRenderer, lines.get(i), 4, 3 + i * 10, module.color);
        }
        return new int[] {width, height};
    }

    private static void panel(DrawContext context, Module module, int width, int height) {
        if (!module.background) return;
        Theme.roundedRect(context, 0, 0, width, height, Theme.HUD_BACKGROUND);
        context.fill(0, 2, 1, height - 2, Theme.BLOOD);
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
        int width = Math.max(110, client.textRenderer.getWidth(name) + 8);
        panel(context, module, width, 30);
        context.drawTextWithShadow(client.textRenderer, name, 4, 4, module.color);
        context.drawTextWithShadow(client.textRenderer,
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
                context.drawTextWithShadow(client.textRenderer, "-", 8, y + 4, Theme.SECONDARY_TEXT);
                continue;
            }
            context.drawItem(stack, 3, y);
            if (stack.isDamageable()) {
                int percent = 100 * (stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage();
                context.drawTextWithShadow(client.textRenderer, percent + "%", 23, y + 4,
                        percent <= 20 ? Theme.BLOOD : module.color);
            }
        }
        return new int[] {width, height};
    }

    private static int[] potions(DrawContext context, MinecraftClient client, Module module) {
        List<String> lines = new ArrayList<>();
        for (StatusEffectInstance effect : client.player.getStatusEffects()) {
            String time = "inf";
            if (!effect.isInfinite()) {
                int seconds = effect.getDuration() / 20;
                time = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            }
            lines.add(effect.getEffectType().value().getName().getString()
                    + " " + (effect.getAmplifier() + 1) + "  " + time);
        }
        return drawLines(context, client, module, lines);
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
            Theme.roundedRect(context, x, y, width, 20, down ? Theme.CRIMSON : Theme.HUD_BACKGROUND);
        }
        context.drawCenteredTextWithShadow(client.textRenderer, label, x + width / 2, y + 6, module.color);
    }
}
