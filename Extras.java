package dev.sevenix;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;

/** Crosshair, hit marker, free look, fullbright and other client conveniences. */
public final class Extras {
    public static boolean freeLooking;
    public static float lookYaw;
    public static float lookPitch;
    public static float worldFov;

    private static Perspective previous;
    private static ServerInfo lastServer;
    private static long hitAt;
    private static boolean wasDead;
    private static int ticks;
    private static long sessionTicks;
    private static boolean gaveNightVision;

    private Extras() {}

    public static void register() {
        Waypoints.registerCommand();
        CommandKeys.registerCommand();

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) {
                hitAt = System.currentTimeMillis();
                Fx.hit(entity);
                Stats.hit(entity);
            }
            return ActionResult.PASS;
        });

        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (context, counter) -> {
            if (Modules.get("crosshair").enabled && MinecraftClient.getInstance().options.getPerspective().isFirstPerson()) {
                crosshair(context);
            } else {
                vanilla.render(context, counter);
            }
            BlockHighlight.render(context, counter);
            Fx.render(context, counter);
            if (Modules.get("hitmarker").enabled && System.currentTimeMillis() - hitAt < 250) hitMarker(context);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS, vanilla -> (context, counter) -> {
            if (!Modules.get("hideeffects").enabled) vanilla.render(context, counter);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, vanilla -> (context, counter) -> {
            if (Modules.get("hidescoreboard").enabled) return;
            Module board = Modules.get("scoreboard");
            float scale = board.enabled ? board.value : 1f;
            // Scale around the middle of the right edge, where the scoreboard sits.
            float x = context.getScaledWindowWidth();
            float y = context.getScaledWindowHeight() / 2f;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(x, y);
            context.getMatrices().scale(scale, scale);
            context.getMatrices().translate(-x, -y);
            vanilla.render(context, counter);
            context.getMatrices().popMatrix();
        });

        ItemTooltipCallback.EVENT.register((stack, tooltipContext, type, lines) -> {
            if (!Modules.get("tooltips").enabled || !stack.isDamageable()) return;
            lines.add(Text.literal("Durability " + (stack.getMaxDamage() - stack.getDamage()) + " / "
                    + stack.getMaxDamage()).formatted(Formatting.GRAY));
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> lastServer = client.getCurrentServerEntry());

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof DisconnectedScreen) || lastServer == null) return;
            if (!Modules.get("reconnect").enabled) return;
            Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("Reconnect"), button ->
                    ConnectScreen.connect(new MultiplayerScreen(new TitleScreen()), client,
                            ServerAddress.parse(lastServer.address), lastServer, false, null))
                    .dimensions(width / 2 - 100, height - 32, 200, 20).build());
        });
    }

    private static void crosshair(DrawContext context) {
        Module m = Modules.get("crosshair");
        int x = context.getScaledWindowWidth() / 2;
        int y = context.getScaledWindowHeight() / 2;
        int length = Math.round(m.value);
        context.fill(x - length - 2, y, x - 2, y + 1, m.color);
        context.fill(x + 3, y, x + length + 3, y + 1, m.color);
        context.fill(x, y - length - 2, x + 1, y - 2, m.color);
        context.fill(x, y + 3, x + 1, y + length + 3, m.color);
        context.fill(x, y, x + 1, y + 1, m.color);
    }

    private static void hitMarker(DrawContext context) {
        int x = context.getScaledWindowWidth() / 2;
        int y = context.getScaledWindowHeight() / 2;
        int color = Modules.get("hitmarker").color;
        for (int i = 3; i < 7; i++) {
            context.fill(x - i, y - i, x - i + 1, y - i + 1, color);
            context.fill(x + i, y - i, x + i + 1, y - i + 1, color);
            context.fill(x - i, y + i, x - i + 1, y + i + 1, color);
            context.fill(x + i, y + i, x + i + 1, y + i + 1, color);
        }
    }

    public static void tick(MinecraftClient client) {
        freeLook(client);
        CommandKeys.tick(client);
        if (client.currentScreen instanceof TitleScreen && Modules.get("mainmenu").enabled) {
            client.setScreen(new RexTitleScreen());
        }
        if (client.player == null || client.world == null) return;

        sessionTicks++;
        if (++ticks % 20 == 0) {
            GuiSettings.get().playSeconds++;
            if (ticks % 1200 == 0) GuiSettings.get().save();
        }

        boolean dead = client.player.isDead();
        if (dead && !wasDead) Waypoints.add(client, "Death");
        wasDead = dead;

        // Fullbright is a night vision effect that exists only on this client.
        boolean fullbright = Modules.get("fullbright").enabled;
        StatusEffectInstance current = client.player.getStatusEffect(StatusEffects.NIGHT_VISION);
        if (fullbright && (current == null || gaveNightVision && current.getDuration() < 300)) {
            client.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 1200, 0, false, false, false));
            gaveNightVision = true;
        } else if (!fullbright && gaveNightVision) {
            client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            gaveNightVision = false;
        }
    }

    private static void freeLook(MinecraftClient client) {
        Module m = Modules.get("freelook");
        boolean held = m.enabled && m.key > 0 && client.player != null && client.currentScreen == null
                && InputUtil.isKeyPressed(client.getWindow(), m.key);
        if (held == freeLooking) return;
        if (held) {
            previous = client.options.getPerspective();
            lookYaw = client.player.getYaw();
            lookPitch = client.player.getPitch();
            client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        } else if (previous != null) {
            client.options.setPerspective(previous);
        }
        freeLooking = held;
    }

    private static String time(long seconds) {
        return seconds / 3600 + "h " + seconds / 60 % 60 + "m";
    }

    public static List<String> playtime() {
        return List.of("Session " + time(sessionTicks / 20), "Total " + time(GuiSettings.get().playSeconds));
    }

    public static List<String> heldItem(MinecraftClient client) {
        ItemStack stack = client.player.getMainHandStack();
        if (stack.isEmpty()) return List.of();
        List<String> lines = new ArrayList<>();
        lines.add(stack.getName().getString() + (stack.getCount() > 1 ? " x" + stack.getCount() : ""));
        if (stack.isDamageable()) {
            lines.add("Durability " + (stack.getMaxDamage() - stack.getDamage()) + "/" + stack.getMaxDamage());
        }
        return lines;
    }
}
