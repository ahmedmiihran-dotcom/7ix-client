package dev.sevenix;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One JSON file per profile in config/rexcess1ve/. */
public final class Config {
    private static final Logger LOG = LoggerFactory.getLogger("Rexcess1ve");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<String> PROFILES = List.of("default", "crystal", "practice");
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("rexcess1ve");
    private static final Path OLD_DIR = FabricLoader.getInstance().getConfigDir().resolve("7ix");
    private static int current;

    private Config() {}

    /** Copies profiles saved under the old name. The old files are left untouched. */
    public static void migrate() {
        for (String name : PROFILES) {
            Path old = OLD_DIR.resolve(name + ".json");
            Path target = DIR.resolve(name + ".json");
            if (!Files.exists(old) || Files.exists(target)) continue;
            try {
                Files.createDirectories(DIR);
                Files.copy(old, target);
            } catch (IOException e) {
                LOG.error("Could not copy old config {}", old, e);
            }
        }
    }

    public static String profile() {
        return PROFILES.get(current);
    }

    public static void nextProfile() {
        save();
        current = (current + 1) % PROFILES.size();
        load();
    }

    public static void select(int index) {
        if (index == current) return;
        save();
        current = index;
        load();
    }

    public static void save() {
        JsonObject root = new JsonObject();
        for (Module m : Modules.ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("key", m.key);
            o.addProperty("x", m.x);
            o.addProperty("y", m.y);
            o.addProperty("scale", m.scale);
            o.addProperty("color", m.color);
            o.addProperty("background", m.background);
            o.addProperty("bgColor", m.bgColor);
            o.addProperty("rainbow", m.rainbow);
            o.addProperty("value", m.value);
            o.addProperty("font", m.font);
            o.addProperty("pressedColor", m.pressedColor);
            o.addProperty("label", m.label);
            root.add(m.id, o);
        }
        try {
            Files.createDirectories(DIR);
            Path file = DIR.resolve(profile() + ".json");
            Path temp = DIR.resolve(profile() + ".json.tmp");
            Files.writeString(temp, GSON.toJson(root));
            // Write to a temp file first so a crash cannot leave half a config.
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.error("Could not save config", e);
        }
    }

    public static void load() {
        for (Module m : Modules.ALL) m.reset();
        Path file = DIR.resolve(profile() + ".json");
        if (!Files.exists(file)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (Module m : Modules.ALL) {
                if (!root.has(m.id)) continue;
                JsonObject o = root.getAsJsonObject(m.id);
                if (o.has("enabled")) m.enabled = o.get("enabled").getAsBoolean();
                if (o.has("key")) m.key = o.get("key").getAsInt();
                if (o.has("x")) m.x = o.get("x").getAsInt();
                if (o.has("y")) m.y = o.get("y").getAsInt();
                if (o.has("scale")) m.scale = o.get("scale").getAsFloat();
                if (o.has("color")) m.color = o.get("color").getAsInt();
                if (o.has("background")) m.background = o.get("background").getAsBoolean();
                if (o.has("bgColor")) m.bgColor = o.get("bgColor").getAsInt();
                if (o.has("rainbow")) m.rainbow = o.get("rainbow").getAsBoolean();
                if (o.has("font")) m.font = o.get("font").getAsInt();
                if (o.has("pressedColor")) m.pressedColor = o.get("pressedColor").getAsInt();
                if (o.has("label")) m.label = o.get("label").getAsString();
                if (o.has("value")) m.value = Math.max(m.min, Math.min(m.max, o.get("value").getAsFloat()));
            }
        } catch (IOException | RuntimeException e) {
            LOG.error("Could not read {}, using defaults", file, e);
        }
    }
}
