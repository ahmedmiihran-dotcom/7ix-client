package dev.sevenix;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.slf4j.LoggerFactory;

/** Saved places per server or world. Use /wp add, /wp remove and /wp clear. */
public final class Waypoints {
    record Point(String name, int x, int y, int z, String dimension) {}

    private static final Gson GSON = new Gson();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rexcess1ve").resolve("waypoints.json");
    private static Map<String, List<Point>> all;

    private Waypoints() {}

    private static Map<String, List<Point>> all() {
        if (all == null) {
            try {
                if (Files.exists(FILE)) {
                    all = GSON.fromJson(Files.readString(FILE), new TypeToken<Map<String, List<Point>>>() {}.getType());
                }
            } catch (IOException | RuntimeException e) {
                LoggerFactory.getLogger("Rexcess1ve").error("Could not read waypoints", e);
            }
            if (all == null) all = new HashMap<>();
        }
        return all;
    }

    private static List<Point> here(MinecraftClient client) {
        String key = "unknown";
        if (client.getCurrentServerEntry() != null) {
            key = client.getCurrentServerEntry().address;
        } else if (client.getServer() != null) {
            key = "world:" + client.getServer().getSaveProperties().getLevelName();
        }
        return all().computeIfAbsent(key, k -> new ArrayList<>());
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(all()));
        } catch (IOException e) {
            LoggerFactory.getLogger("Rexcess1ve").error("Could not save waypoints", e);
        }
    }

    public static void add(MinecraftClient client, String name) {
        List<Point> points = here(client);
        points.removeIf(p -> p.name().equalsIgnoreCase(name));
        points.add(new Point(name, client.player.getBlockPos().getX(), client.player.getBlockPos().getY(),
                client.player.getBlockPos().getZ(), dimension(client)));
        save();
    }

    private static String dimension(MinecraftClient client) {
        return client.world.getRegistryKey().getValue().getPath();
    }

    /** One line per waypoint in this dimension: arrow, name and distance. */
    public static List<String> lines(MinecraftClient client, boolean deathOnly) {
        List<String> lines = new ArrayList<>();
        for (Point p : here(client)) {
            if (p.name().equals("Death") != deathOnly || !p.dimension().equals(dimension(client))) continue;
            double dx = p.x() + 0.5 - client.player.getX();
            double dz = p.z() + 0.5 - client.player.getZ();
            float turn = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - client.player.getYaw());
            String arrow = Math.abs(turn) < 30 ? "^" : Math.abs(turn) > 150 ? "v" : turn > 0 ? ">" : "<";
            lines.add(String.format(Locale.ROOT, "%s %s %.0fm (%d %d %d)",
                    arrow, p.name(), Math.sqrt(dx * dx + dz * dz), p.x(), p.y(), p.z()));
        }
        return lines;
    }

    public static void registerCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(literal("wp")
                .then(literal("add").then(argument("name", StringArgumentType.word()).executes(context -> {
                    String name = StringArgumentType.getString(context, "name");
                    add(context.getSource().getClient(), name);
                    context.getSource().sendFeedback(Text.literal("Saved waypoint " + name));
                    return 1;
                })))
                .then(literal("remove").then(argument("name", StringArgumentType.word()).executes(context -> {
                    String name = StringArgumentType.getString(context, "name");
                    here(context.getSource().getClient()).removeIf(p -> p.name().equalsIgnoreCase(name));
                    save();
                    context.getSource().sendFeedback(Text.literal("Removed waypoint " + name));
                    return 1;
                })))
                .then(literal("clear").executes(context -> {
                    here(context.getSource().getClient()).clear();
                    save();
                    context.getSource().sendFeedback(Text.literal("Cleared waypoints here"));
                    return 1;
                }))));
    }
}
