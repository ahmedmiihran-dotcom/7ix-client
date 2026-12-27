package dev.sevenix;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public final class ClickGuiScreen extends Screen {
    private static final int W = 340;
    private static final int H = 220;
    private static final int ROW = 30;
    private static final int LIST_TOP = 52;
    private static final int[] COLORS = {Theme.TEXT, Theme.BLOOD, 0xFFFFC857, 0xFF6EE7B7, 0xFF7DD3FC};

    private final Map<Module, Float> toggleAnimation = new HashMap<>();
    private Module.Category category = Module.Category.COMBAT;
    private Module expanded;
    private Module binding;
    private String search = "";
    private float scroll;
    private float shownScroll;

    public ClickGuiScreen() {
        super(Text.literal("7ix Client"));
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    private List<Module> visible() {
        String query = search.toLowerCase(Locale.ROOT);
        return Modules.ALL.stream()
                .filter(m -> query.isEmpty() ? m.category == category
                        : m.name.toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    private int rowHeight(Module module) {
        return module == expanded ? ROW + 18 : ROW;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int x = left();
        int y = top();
        Theme.roundedRect(context, x - 2, y - 2, W + 4, H + 4, Theme.GLOW);
        Theme.roundedRect(context, x, y, W, H, Theme.BACKGROUND);

        context.drawTextWithShadow(textRenderer, "7ix Client", x + 10, y + 8, Theme.BLOOD);
        context.drawTextWithShadow(textRenderer, "ULTIMATE PVP EDITION", x + 10, y + 20, Theme.SECONDARY_TEXT);
        Theme.roundedRect(context, x + 180, y + 10, 150, 16, Theme.PANEL);
        context.drawTextWithShadow(textRenderer, search.isEmpty() ? "Type to search..." : search + "_",
                x + 185, y + 14, search.isEmpty() ? Theme.SECONDARY_TEXT : Theme.TEXT);

        int cy = y + 40;
        for (Module.Category c : Module.Category.values()) {
            boolean selected = c == category && search.isEmpty();
            if (selected) Theme.roundedRect(context, x + 6, cy, 80, 18, Theme.DARK_RED);
            context.drawTextWithShadow(textRenderer, c.name().replace('_', ' '), x + 12, cy + 5,
                    selected ? Theme.TEXT : Theme.SECONDARY_TEXT);
            cy += 22;
        }
        button(context, x + 6, y + H - 44, "Edit HUD");
        button(context, x + 6, y + H - 24, "Profile: " + Config.profile());

        shownScroll += (scroll - shownScroll) * Math.min(1f, delta * 0.5f);
        context.enableScissor(x + 92, y + LIST_TOP - 14, x + W - 6, y + H - 16);
        int rowY = y + LIST_TOP - 14 - Math.round(shownScroll);
        for (Module module : visible()) {
            drawRow(context, module, x + 92, rowY);
            rowY += rowHeight(module) + 4;
        }
        context.disableScissor();
        context.drawTextWithShadow(textRenderer,
                binding == null ? "Right-click a module for settings" : "Press a key (Esc clears)",
                x + 92, y + H - 12, Theme.SECONDARY_TEXT);
    }

    private void button(DrawContext context, int x, int y, String label) {
        Theme.roundedRect(context, x, y, 80, 16, Theme.PANEL);
        context.drawTextWithShadow(textRenderer, label, x + 5, y + 4, Theme.TEXT);
    }

    private void drawRow(DrawContext context, Module module, int x, int y) {
        if (module.enabled) Theme.roundedRect(context, x, y, 242, rowHeight(module), Theme.CRIMSON);
        Theme.roundedRect(context, x + 1, y + 1, 240, rowHeight(module) - 2, Theme.PANEL);
        context.drawTextWithShadow(textRenderer, module.name, x + 7, y + 6, Theme.TEXT);
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(module.description, 200),
                x + 7, y + 17, Theme.SECONDARY_TEXT);

        float current = toggleAnimation.getOrDefault(module, module.enabled ? 1f : 0f);
        current += ((module.enabled ? 1f : 0f) - current) * 0.25f;
        toggleAnimation.put(module, current);
        Theme.roundedRect(context, x + 212, y + 9, 22, 12, module.enabled ? Theme.CRIMSON : Theme.DISABLED);
        Theme.roundedRect(context, x + 214 + Math.round(current * 10), y + 11, 8, 8, Theme.TEXT);

        if (module == expanded) {
            String key = module.key == GLFW.GLFW_KEY_UNKNOWN ? "none"
                    : InputUtil.Type.KEYSYM.createFromCode(module.key).getLocalizedText().getString();
            context.drawTextWithShadow(textRenderer, "Key: " + textRenderer.trimToWidth(key, 45), x + 7, y + 34, Theme.TEXT);
            if (module.renderer != null) {
                context.drawTextWithShadow(textRenderer, "BG: " + (module.background ? "on" : "off"), x + 85, y + 34, Theme.TEXT);
                context.drawTextWithShadow(textRenderer, "Color", x + 140, y + 34, module.color);
            }
            context.drawTextWithShadow(textRenderer, "Reset", x + 200, y + 34, Theme.BLOOD);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x();
        double my = click.y();
        int x = left();
        int y = top();
        if (mx >= x + 6 && mx < x + 86) {
            int cy = y + 40;
            for (Module.Category c : Module.Category.values()) {
                if (my >= cy && my < cy + 18) {
                    category = c;
                    search = "";
                    scroll = 0;
                    return true;
                }
                cy += 22;
            }
            if (my >= y + H - 44 && my < y + H - 28) {
                client.setScreen(new HudEditorScreen(this));
            } else if (my >= y + H - 24 && my < y + H - 8) {
                Config.nextProfile();
            }
            return true;
        }
        if (mx < x + 92 || mx >= x + 334 || my < y + LIST_TOP - 14 || my >= y + H - 16) return false;

        int rowY = y + LIST_TOP - 14 - Math.round(shownScroll);
        for (Module module : visible()) {
            int h = rowHeight(module);
            if (my >= rowY && my < rowY + h) {
                if (module == expanded && my >= rowY + ROW) {
                    double rx = mx - (x + 92);
                    if (rx < 80) {
                        binding = module;
                    } else if (rx < 135 && module.renderer != null) {
                        module.background = !module.background;
                    } else if (rx < 190 && module.renderer != null) {
                        module.color = nextColor(module.color);
                    } else if (rx >= 195) {
                        module.reset();
                    }
                } else if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                    expanded = expanded == module ? null : module;
                } else {
                    module.toggle();
                }
                Config.save();
                return true;
            }
            rowY += h + 4;
        }
        return false;
    }

    private static int nextColor(int color) {
        for (int i = 0; i < COLORS.length; i++) {
            if (COLORS[i] == color) return COLORS[(i + 1) % COLORS.length];
        }
        return COLORS[0];
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int total = visible().stream().mapToInt(m -> rowHeight(m) + 4).sum();
        float max = Math.max(0, total - (H - LIST_TOP - 2));
        scroll = (float) Math.max(0, Math.min(max, scroll - vertical * 20));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (binding != null) {
            binding.key = input.key() == GLFW.GLFW_KEY_ESCAPE ? GLFW.GLFW_KEY_UNKNOWN : input.key();
            binding = null;
            Config.save();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            scroll = 0;
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (binding == null && search.length() < 24) {
            search += input.asString();
            scroll = 0;
        }
        return true;
    }

    @Override
    public void close() {
        Config.save();
        super.close();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
