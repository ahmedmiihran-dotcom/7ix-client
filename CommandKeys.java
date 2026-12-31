package dev.sevenix;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

/** Runs a saved command or chat message when its key is pressed. One press sends it once. */
public final class CommandKeys {
    private static final class Binding {
        int key;
        String command;

        Binding(int key, String command) {
            this.key = key;
            this.command = command;
        }
    }

    /** Ranges of key codes that GLFW defines. */
    private static final int[][] KEYS = {{39, 39}, {44, 57}, {59, 59}, {61, 61}, {65, 93}, {96, 96},
            {256, 269}, {280, 284}, {290, 314}, {320, 336}, {340, 348}};
    private static final long COOLDOWN_MS = 500;
    private static final Gson GSON = new Gson();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rexcess1ve").resolve("commands.json");

    private static final Set<Integer> held = new HashSet<>();
    private static List<Binding> bindings;
    private static String pending;
    private static boolean released;
    private static long sentAt;

    private CommandKeys() {}

    private static List<Binding> bindings() {
        if (bindings == null) {
            try {
                if (Files.exists(FILE)) {
                    bindings = GSON.fromJson(Files.readString(FILE), new TypeToken<List<Binding>>() {}.getType());
                }
            } catch (IOException | RuntimeException e) {
                LoggerFactory.getLogger("Rexcess1ve").error("Could not read command keys", e);
            }
            if (bindings == null) bindings = new ArrayList<>();
        }
        return bindings;
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(bindings()));
        } catch (IOException e) {
            LoggerFactory.getLogger("Rexcess1ve").error("Could not save command keys", e);
        }
    }

    private static String keyName(int key) {
        return InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
    }

    private static void say(MinecraftClient client, String message) {
        if (client.player != null) client.player.sendMessage(Text.literal(message), false);
    }

    private static int firstPressed(MinecraftClient client) {
        for (int[] range : KEYS) {
            for (int key = range[0]; key <= range[1]; key++) {
                if (InputUtil.isKeyPressed(client.getWindow(), key)) return key;
            }
        }
        return GLFW.GLFW_KEY_UNKNOWN;
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null) return;
        if (pending != null) {
            capture(client);
            return;
        }
        for (Binding binding : bindings()) {
            if (!InputUtil.isKeyPressed(client.getWindow(), binding.key)) {
                held.remove(binding.key);
                continue;
            }
            // Keys typed into chat or menus are marked as held, so they do not fire afterwards.
            if (!held.add(binding.key) || client.currentScreen != null) continue;
            if (!Modules.get("commandkeys").enabled || System.currentTimeMillis() - sentAt < COOLDOWN_MS) continue;
            sentAt = System.currentTimeMillis();
            if (binding.command.startsWith("/")) {
                client.player.networkHandler.sendChatCommand(binding.command.substring(1));
            } else {
                client.player.networkHandler.sendChatMessage(binding.command);
            }
        }
    }

    private static void capture(MinecraftClient client) {
        if (client.currentScreen != null) return;
        int key = firstPressed(client);
        // Wait until Enter from the chat box has been let go.
        if (!released) {
            released = key == GLFW.GLFW_KEY_UNKNOWN;
            return;
        }
        if (key == GLFW.GLFW_KEY_UNKNOWN) return;
        String command = pending;
        pending = null;
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            say(client, "Command key cancelled");
            return;
        }
        bindings().removeIf(b -> b.key == key);
        bindings().add(new Binding(key, command));
        held.add(key);
        save();
        say(client, keyName(key) + " now runs " + command);
    }

    public static void registerCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(literal("ck")
                .then(literal("add").then(argument("command", StringArgumentType.greedyString()).executes(context -> {
                    pending = StringArgumentType.getString(context, "command");
                    released = false;
                    context.getSource().sendFeedback(Text.literal("Now press the key for " + pending));
                    return 1;
                })))
                .then(literal("list").executes(context -> {
                    if (bindings().isEmpty()) context.getSource().sendFeedback(Text.literal("No command keys yet"));
                    for (int i = 0; i < bindings().size(); i++) {
                        Binding b = bindings().get(i);
                        context.getSource().sendFeedback(Text.literal((i + 1) + ". " + keyName(b.key) + ": " + b.command));
                    }
                    return 1;
                }))
                .then(literal("remove").then(argument("number", IntegerArgumentType.integer(1)).executes(context -> {
                    int index = IntegerArgumentType.getInteger(context, "number") - 1;
                    if (index >= bindings().size()) {
                        context.getSource().sendError(Text.literal("No command key with that number"));
                        return 0;
                    }
                    bindings().remove(index);
                    save();
                    context.getSource().sendFeedback(Text.literal("Removed"));
                    return 1;
                })))));
    }
}
