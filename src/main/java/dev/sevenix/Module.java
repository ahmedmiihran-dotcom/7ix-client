package dev.sevenix;

import java.util.List;
import java.util.function.Function;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

public final class Module {
    public enum Category { COMBAT, CRYSTAL_PVP, MOVEMENT, PLAYER, VISUAL, ESP, WORLD, HUD, MISC }

    /** Draws a HUD element at (0,0) and returns its {width, height}. */
    public interface Renderer {
        int[] render(DrawContext context, MinecraftClient client, Module module);
    }

    public final String id;
    public final String name;
    public final String description;
    public final Category category;
    public final Renderer renderer;
    private final int defaultX;
    private final int defaultY;

    public boolean enabled;
    private boolean defaultOn;
    public int key = GLFW.GLFW_KEY_UNKNOWN;
    public int x;
    public int y;
    public float scale;
    public int color;
    public boolean background;
    public int bgColor;
    public boolean rainbow;
    /** Index into Draw.FAMILIES. */
    public int font;
    /** Colour of a pressed key; 0 follows the menu accent. */
    public int pressedColor;
    /** Text the player typed, for the Custom Name module. */
    public String label = DEFAULT_LABEL;
    public static final String DEFAULT_LABEL = "Rexcess1ve";
    public String valueName;
    public String format;
    public float value;
    public float min;
    public float max;
    public boolean usesColor;
    private float defaultValue;
    private int defaultKey = GLFW.GLFW_KEY_UNKNOWN;
    private int defaultColor = Theme.TEXT;
    public int width = 60;
    public int height = 14;

    private Module(String id, String name, Category category, String description,
                   int x, int y, Renderer renderer) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.description = description;
        this.defaultX = x;
        this.defaultY = y;
        this.renderer = renderer;
        this.usesColor = renderer != null;
        reset();
    }

    public static Module hud(String id, String name, Category category, String description,
                             int x, int y, Renderer renderer) {
        return new Module(id, name, category, description, x, y, renderer);
    }

    public static Module toggleOnly(String id, String name, Category category, String description) {
        return new Module(id, name, category, description, 0, 0, null);
    }

    public static Module text(String id, String name, Category category, String description,
                              int x, int y, Function<MinecraftClient, List<String>> lines) {
        return new Module(id, name, category, description, x, y,
                (context, client, module) -> Modules.drawLines(context, client, module, lines.apply(client)));
    }

    public void toggle() {
        enabled = !enabled;
        if (!enabled) Modules.onDisable(this);
    }

    /** Adds one adjustable number, shown as a slider. */
    public Module number(String name, float min, float max, float start, String format) {
        this.valueName = name;
        this.min = min;
        this.max = max;
        this.value = this.defaultValue = start;
        this.format = format;
        return this;
    }

    public Module colored() {
        usesColor = true;
        color = defaultColor = 0xFFFF2E55;
        return this;
    }

    /** A colour setting that starts at the given colour, opacity included. */
    public Module colored(int start) {
        usesColor = true;
        color = defaultColor = start;
        return this;
    }

    public Module onByDefault() {
        defaultOn = enabled = true;
        return this;
    }

    public Module bound(int start) {
        key = defaultKey = start;
        return this;
    }

    public void resetLayout() {
        x = defaultX;
        y = defaultY;
        scale = 1.0f;
    }

    public void reset() {
        if (enabled) toggle();
        enabled = defaultOn;
        key = defaultKey;
        value = defaultValue;
        resetLayout();
        color = defaultColor;
        background = true;
        bgColor = Theme.HUD_BACKGROUND;
        rainbow = false;
        font = 0;
        pressedColor = 0;
        label = DEFAULT_LABEL;
    }
}
