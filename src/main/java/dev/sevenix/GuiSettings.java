package dev.sevenix;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

/** Menu appearance, shared by all profiles. */
public final class GuiSettings {
    public int accent = 0xFFFF2E55;
    public float scale = 1.0f;
    public float transparency = 0f;
    public float glow = 0.6f;
    /** Colours and layout of the Shift menu, changed under Settings > Customize. */
    public int background = 0xF0101014;
    public int card = 0xFF222228;
    public int text = 0xFFFFFFFF;
    public int columns = 4;
    public boolean dockBottom = false;
    public float corners = 1f;
    /** Texture Studio colours, by group. */
    public java.util.Map<String, Integer> tints = new java.util.HashMap<>();
    public float bestCps = 0f;
    public long playSeconds = 0;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rexcess1ve").resolve("gui.json");
    private static GuiSettings instance;

    public static GuiSettings get() {
        if (instance == null) {
            try {
                if (Files.exists(FILE)) instance = GSON.fromJson(Files.readString(FILE), GuiSettings.class);
            } catch (IOException | RuntimeException e) {
                LoggerFactory.getLogger("Rexcess1ve").error("Could not read menu settings", e);
            }
            if (instance == null) instance = new GuiSettings();
        }
        return instance;
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException e) {
            LoggerFactory.getLogger("Rexcess1ve").error("Could not save menu settings", e);
        }
    }
}
