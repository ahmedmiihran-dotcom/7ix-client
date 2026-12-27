package dev.sevenix;

import java.util.List;
import java.util.function.Function;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

public final class Module {
    public enum Category { COMBAT, CRYSTAL_PVP, MOVEMENT, PLAYER, VISUAL, RENDER, WORLD, UTILITY, HUD, MISC }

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
    public int key = GLFW.GLFW_KEY_UNKNOWN;
    public int x;
    public int y;
    public float scale;
    public int color;
    public boolean background;
    public int bgColor;
    public boolean rainbow;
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

    public void reset() {
        if (enabled) toggle();
        key = GLFW.GLFW_KEY_UNKNOWN;
        x = defaultX;
        y = defaultY;
        scale = 1.0f;
        color = Theme.TEXT;
        background = true;
        bgColor = Theme.HUD_BACKGROUND;
        rainbow = false;
    }
}
