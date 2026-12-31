package dev.sevenix;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** The menu, laid out on a 460x290 canvas that is scaled to fit the screen. */
public final class ClickGuiScreen extends Screen {
    private static final int W = 460;
    private static final int H = 290;
    private static final int WINDOW = 0x22141A;
    private static final int RAIL = 0xFF190E13;
    private static final int CARD = 0xFF2D1A21;
    private static final int SOFT = 0xFF43242D;
    private static final int TRACK = 0xFF54383F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFFB59AA2;
    private static final int[] SWATCHES = {0xFFFFFFFF, 0xFFFF2E55, 0xFFFF9F43, 0xFFFFD93D,
            0xFF3DDC97, 0xFF4DB8FF, 0xFF9B7BFF};
    private static final Module.Category[] TABS = Module.Category.values();

    private record Hit(int x, int y, int w, int h, Runnable left, Runnable right) {}
    private record Drag(int x, int y, int w, int h, BiConsumer<Float, Float> set) {}

    private final GuiSettings gui = GuiSettings.get();
    private final List<Hit> hits = new ArrayList<>();
    private final List<Drag> drags = new ArrayList<>();
    private Module.Category category = Module.Category.COMBAT;
    private boolean settingsTab;
    private Module selected;
    private Module binding;
    private boolean bindingMenu;
    private boolean editBackground;
    private Drag dragging;
    private String search = "";
    private String notice = "";
    private int scrollRow;
    private float unit = 1f;
    private float originX;
    private float originY;

    private final net.minecraft.client.gui.screen.Screen parent;

    public ClickGuiScreen() {
        this(null);
    }

    /** With a parent (the title screen), closing the menu goes back to it. */
    public ClickGuiScreen(net.minecraft.client.gui.screen.Screen parent) {
        super(Text.literal("Rexcess1ve"));
        this.parent = parent;
    }

    private static String label(Module.Category c) {
        return switch (c) {
            case CRYSTAL_PVP -> "Crystal PvP";
            case ESP -> "ESP";
            case HUD -> "HUD";
            case VISUAL -> "Visuals";
            default -> c.name().charAt(0) + c.name().substring(1).toLowerCase(Locale.ROOT);
        };
    }

    private List<Module> visible() {
        String query = search.toLowerCase(Locale.ROOT);
        return Modules.ALL.stream()
                .filter(m -> query.isEmpty() ? m.category == category
                        : (m.name + " " + m.description + " " + label(m.category))
                                .toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        unit = Math.min((width - 8f) / W, (height - 8f) / H) * gui.scale;
        unit = Math.min(unit, Math.min((width - 4f) / W, (height - 4f) / H));
        float pixels = client.getWindow().getScaleFactor();
        unit = Draw.fontScale(unit * pixels) / pixels;
        // Start on a whole screen pixel so that letters stay sharp.
        originX = Math.round((width - W * unit) / 2f * pixels) / pixels;
        originY = Math.round((height - H * unit) / 2f * pixels) / pixels;
        hits.clear();
        drags.clear();

        c.getMatrices().pushMatrix();
        c.getMatrices().translate(originX, originY);
        c.getMatrices().scale(unit, unit);
        int alpha = Math.round(255 * (1f - gui.transparency)) << 24;
        Draw.round(c, -3, -3, W + 6, H + 6, 21, withAlpha(gui.accent, Math.round(gui.glow * 110)));
        Draw.round(c, 0, 0, W, H, 18, alpha | WINDOW);
        rail(c);
        if (settingsTab) {
            settingsPage(c);
        } else {
            modulePage(c);
        }
        c.getMatrices().popMatrix();
    }

    private void rail(DrawContext c) {
        Draw.round(c, 6, 6, 30, H - 12, 13, RAIL);
        Draw.round(c, 11, 11, 20, 20, 7, gui.accent);
        Draw.icon(c, "logo", 11, 11, 20, WHITE);
        for (int i = 0; i < TABS.length; i++) {
            Module.Category tab = TABS[i];
            int y = 35 + i * 22;
            boolean active = !settingsTab && tab == category && search.isEmpty();
            if (active) Draw.round(c, 11, y, 20, 20, 7, gui.accent);
            Draw.icon(c, tab.name().toLowerCase(Locale.ROOT), 14, y + 3, 14, active ? WHITE : MUTED);
            hit(11, y, 20, 20, () -> {
                category = tab;
                settingsTab = false;
                search = "";
                scrollRow = 0;
            });
        }
        if (settingsTab) Draw.round(c, 11, 259, 20, 20, 7, gui.accent);
        Draw.icon(c, "settings", 14, 262, 14, settingsTab ? WHITE : MUTED);
        hit(11, 259, 20, 20, () -> settingsTab = true);
    }

    private void modulePage(DrawContext c) {
        text(c, search.isEmpty() ? label(category) : "Results", 44, 12, WHITE);
        text(c, notice.isEmpty() ? "Right-click a card for settings" : notice, 44, 28, MUTED);
        Draw.round(c, 180, 9, 116, 17, 8, CARD);
        text(c, search.isEmpty() ? "Type to search" : Draw.trim(font(), search, 88) + "_", 189, 13,
                search.isEmpty() ? MUTED : WHITE);
        if (!search.isEmpty()) {
            text(c, "x", 284, 13, WHITE);
            hit(280, 9, 16, 17, () -> search = "");
        }

        List<Module> list = visible();
        if (list.isEmpty()) text(c, "No results", 44, 60, MUTED);
        int rows = (list.size() + 2) / 3;
        scrollRow = Math.max(0, Math.min(scrollRow, rows - 4));
        for (int i = scrollRow * 3; i < Math.min(list.size(), scrollRow * 3 + 12); i++) {
            card(c, list.get(i), 44 + (i % 3) * 86, 46 + (i / 3 - scrollRow) * 60);
        }
        side(c);
    }

    private void card(DrawContext c, Module m, int x, int y) {
        Draw.round(c, x, y, 80, 55, 11, m == selected ? gui.accent : 0xFF3D252D);
        Draw.round(c, x + 1, y + 1, 78, 53, 10, CARD);
        Draw.icon(c, m.category.name().toLowerCase(Locale.ROOT), x + 8, y + 7, 12, m.enabled ? gui.accent : MUTED);
        text(c, Draw.trim(font(), m.name, 68), x + 7, y + 25, WHITE);
        toggle(c, x + 8, y + 40, m.enabled);
        Draw.icon(c, "sliders", x + 63, y + 40, 10, MUTED);
        hit(x, y, 80, 55, m::toggle, () -> select(m));
        hit(x + 60, y + 36, 18, 18, () -> select(m));
    }

    private void select(Module m) {
        selected = m;
        editBackground = false;
        binding = null;
    }

    private void side(DrawContext c) {
        Draw.round(c, 306, 8, 146, 276, 14, CARD);
        Module m = selected;
        if (m == null) {
            text(c, "No module selected", 316, 18, MUTED);
            return;
        }
        text(c, Draw.trim(font(), m.name, 126), 316, 15, WHITE);
        String key = binding == m ? "Press a key" : "Key: " + keyName(m.key);
        pill(c, 316, 30, 82, Draw.trim(font(), key, 76), false, () -> {
            binding = m;
            notice = "Esc clears the key";
        });
        pill(c, 402, 30, 40, "Reset", false, m::reset);
        int y = 50;
        if (m.valueName != null) {
            float range = m.max - m.min;
            slider(c, 316, y, 126, m.valueName, String.format(Locale.ROOT, m.format, m.value),
                    (m.value - m.min) / range, t -> m.value = m.min + t * range);
            y += 22;
        }
        if (m.renderer != null) {
            slider(c, 316, y, 126, "Size", String.format(Locale.ROOT, "%.1fx", m.scale),
                    (m.scale - 0.5f) / 2.5f, t -> m.scale = 0.5f + t * 2.5f);
            y += 22;
            if (m.usesColor) {
                pill(c, 316, y, 61, "Text", !editBackground, () -> editBackground = false);
                pill(c, 381, y, 61, "Back", editBackground, () -> editBackground = true);
                y += 17;
            }
        }
        if (m.usesColor) picker(c, m, y);
    }

    private void picker(DrawContext c, Module m, int y) {
        boolean back = m.renderer != null && editBackground;
        int current = back ? m.bgColor : m.color;
        float[] hsb = Color.RGBtoHSB(current >> 16 & 255, current >> 8 & 255, current & 255, null);
        int alpha = current >>> 24;
        Consumer<Integer> set = value -> {
            if (back) {
                m.bgColor = value;
                m.background = true;
            } else {
                m.color = value;
                m.rainbow = false;
            }
        };

        // Saturation runs left to right and brightness top to bottom.
        for (int i = 0; i < 126; i++) {
            int top = 0xFF000000 | Color.HSBtoRGB(hsb[0], i / 125f, 1f);
            c.fillGradient(316 + i, y, 317 + i, y + 52, top, 0xFF000000);
        }
        ring(c, 316 + Math.round(hsb[1] * 126), y + Math.round((1 - hsb[2]) * 52), current);
        drags.add(new Drag(316, y, 126, 52, (u, v) ->
                set.accept((alpha << 24) | (Color.HSBtoRGB(hsb[0], u, 1 - v) & 0xFFFFFF))));

        for (int i = 0; i < 126; i++) {
            c.fill(316 + i, y + 57, 317 + i, y + 63, 0xFF000000 | Color.HSBtoRGB(i / 125f, 1f, 1f));
        }
        ring(c, 316 + Math.round(hsb[0] * 126), y + 60, 0xFF000000 | Color.HSBtoRGB(hsb[0], 1f, 1f));
        drags.add(new Drag(316, y + 56, 126, 9, (u, v) -> set.accept((alpha << 24)
                | (Color.HSBtoRGB(u, Math.max(hsb[1], 0.6f), Math.max(hsb[2], 0.6f)) & 0xFFFFFF))));
        y += 68;

        if (m.renderer != null) {
            slider(c, 316, y, 126, "Opacity", alpha * 100 / 255 + "%", alpha / 255f,
                    t -> set.accept((Math.max(10, Math.round(t * 255)) << 24) | (current & 0xFFFFFF)));
            y += 21;
        }
        for (int i = 0; i < SWATCHES.length; i++) {
            int swatch = SWATCHES[i];
            int x = 316 + i * 18;
            Draw.round(c, x, y, 13, 13, 6, swatch);
            hit(x, y, 13, 13, () -> set.accept((alpha << 24) | (swatch & 0xFFFFFF)));
        }
        if (m.renderer != null) {
            y += 17;
            pill(c, 316, y, 61, "Rainbow", m.rainbow, () -> m.rainbow = !m.rainbow);
            pill(c, 381, y, 61, m.background ? "BG on" : "BG off", false, () -> m.background = !m.background);
        }
    }

    private void settingsPage(DrawContext c) {
        text(c, "Settings", 44, 12, WHITE);
        text(c, notice.isEmpty() ? "Menu controls and appearance" : notice, 44, 28, MUTED);

        box(c, 44, 40, "Open menu key");
        String key = bindingMenu ? "Press a key" : SevenixClient.menuKey.getBoundKeyLocalizedText().getString();
        pill(c, 54, 64, 110, key, bindingMenu, () -> bindingMenu = true);

        box(c, 89, 46, "Menu size");
        slider(c, 54, 108, 232, "Scale", Math.round(gui.scale * 100) + "%", (gui.scale - 0.6f) / 0.8f,
                t -> gui.scale = 0.6f + t * 0.8f);

        box(c, 140, 42, "HUD layout");
        pill(c, 54, 162, 90, "Edit HUD", true, () -> client.setScreen(new HudEditorScreen(this)));
        pill(c, 150, 162, 90, "Reset layout", false, () -> Modules.ALL.forEach(Module::resetLayout));

        box(c, 187, 42, "Profile");
        String[] names = {"default", "crystal", "practice"};
        for (int i = 0; i < names.length; i++) {
            int index = i;
            pill(c, 54 + i * 78, 209, 70, names[i], names[i].equals(Config.profile()), () -> {
                Config.select(index);
                selected = null;
            });
        }

        Module fov = Modules.get("fov");
        box(c, 234, 50, "Field of view");
        toggle(c, 266, 240, fov.enabled);
        hit(262, 236, 30, 18, fov::toggle);
        slider(c, 54, 257, 232, "FOV", Math.round(fov.value) + "", (fov.value - fov.min) / (fov.max - fov.min),
                t -> fov.value = fov.min + t * (fov.max - fov.min));

        Draw.round(c, 306, 8, 146, 276, 14, CARD);
        text(c, "Menu colour", 316, 16, WHITE);
        for (int i = 0; i < SWATCHES.length; i++) {
            int swatch = SWATCHES[i];
            Draw.round(c, 316 + i * 18, 36, 13, 13, 6, swatch);
            hit(316 + i * 18, 36, 13, 13, () -> gui.accent = swatch);
        }
        for (int i = 0; i < 126; i++) {
            c.fill(316 + i, 60, 317 + i, 68, 0xFF000000 | Color.HSBtoRGB(i / 125f, 0.82f, 1f));
        }
        drags.add(new Drag(316, 58, 126, 12, (u, v) -> gui.accent = 0xFF000000 | Color.HSBtoRGB(u, 0.82f, 1f)));
        slider(c, 316, 80, 126, "Transparency", Math.round(gui.transparency * 100) + "%", gui.transparency / 0.6f,
                t -> gui.transparency = t * 0.6f);
        slider(c, 316, 108, 126, "Glow", Math.round(gui.glow * 100) + "%", gui.glow, t -> gui.glow = t);
        pill(c, 316, 220, 126, "Resource packs", false, () -> client.setScreen(new PackScreen(
                client.getResourcePackManager(), manager -> {
                    client.options.refreshResourcePacks(manager);
                    client.setScreen(this);
                }, client.getResourcePackDir(), Text.translatable("resourcePack.title"))));
        pill(c, 316, 240, 126, "Click trainer", false, () -> client.setScreen(new ClickTrainerScreen(this)));
        pill(c, 316, 260, 126, "Reset to Blood Red", false, () -> gui.accent = 0xFFFF2E55);
    }

    private void box(DrawContext c, int y, int h, String title) {
        Draw.round(c, 44, y, 252, h, 12, CARD);
        text(c, title, 54, y + 7, WHITE);
    }

    private void toggle(DrawContext c, int x, int y, boolean on) {
        Draw.round(c, x, y, 20, 10, 5, on ? gui.accent : TRACK);
        Draw.round(c, x + (on ? 11 : 1), y + 1, 8, 8, 4, WHITE);
    }

    private void slider(DrawContext c, int x, int y, int w, String name, String value, float t, Consumer<Float> set) {
        float clamped = Math.max(0f, Math.min(1f, t));
        text(c, name, x, y, WHITE);
        text(c, value, x + w - Draw.width(font(), value), y, MUTED);
        Draw.round(c, x, y + 12, w, 4, 2, TRACK);
        Draw.round(c, x, y + 12, Math.max(4, Math.round(w * clamped)), 4, 2, gui.accent);
        Draw.round(c, x + Math.round((w - 8) * clamped), y + 10, 8, 8, 4, WHITE);
        drags.add(new Drag(x, y + 8, w, 12, (u, v) -> set.accept(u)));
    }

    private static void ring(DrawContext c, int x, int y, int color) {
        Draw.round(c, x - 5, y - 5, 10, 10, 5, WHITE);
        Draw.round(c, x - 3, y - 3, 6, 6, 3, 0xFF000000 | color);
    }

    private void pill(DrawContext c, int x, int y, int w, String label, boolean on, Runnable action) {
        Draw.round(c, x, y, w, 14, 7, on ? gui.accent : SOFT);
        text(c, label, x + (w - Draw.width(font(), label)) / 2, y + 3, WHITE);
        hit(x, y, w, 14, action);
    }

    private net.minecraft.client.font.TextRenderer font() {
        return textRenderer;
    }

    private void text(DrawContext c, String value, int x, int y, int color) {
        Draw.text(c, textRenderer, value, x, y, color);
    }

    private static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0xFFFFFF);
    }

    private static String keyName(int key) {
        return key == GLFW.GLFW_KEY_UNKNOWN ? "none"
                : InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
    }

    private void hit(int x, int y, int w, int h, Runnable left) {
        hits.add(new Hit(x, y, w, h, left, null));
    }

    private void hit(int x, int y, int w, int h, Runnable left, Runnable right) {
        hits.add(new Hit(x, y, w, h, left, right));
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private void apply(Drag drag, double mouseX, double mouseY) {
        double mx = (mouseX - originX) / unit;
        double my = (mouseY - originY) / unit;
        drag.set().accept((float) Math.max(0, Math.min(1, (mx - drag.x()) / drag.w())),
                (float) Math.max(0, Math.min(1, (my - drag.y()) / drag.h())));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = (click.x() - originX) / unit;
        double my = (click.y() - originY) / unit;
        notice = "";
        for (Drag drag : drags) {
            if (inside(mx, my, drag.x(), drag.y(), drag.w(), drag.h())) {
                dragging = drag;
                apply(drag, click.x(), click.y());
                return true;
            }
        }
        boolean right = click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        // Later entries are drawn on top, so search from the end.
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!inside(mx, my, hit.x(), hit.y(), hit.w(), hit.h())) continue;
            (right && hit.right() != null ? hit.right() : hit.left()).run();
            save();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (dragging == null) return false;
        apply(dragging, click.x(), click.y());
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging != null) save();
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scrollRow -= (int) Math.signum(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (bindingMenu) {
            if (key != GLFW.GLFW_KEY_ESCAPE) {
                SevenixClient.menuKey.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(key));
                KeyBinding.updateKeysByCode();
                client.options.write();
            }
            bindingMenu = false;
            return true;
        }
        if (binding != null) {
            binding.key = key == GLFW.GLFW_KEY_ESCAPE ? GLFW.GLFW_KEY_UNKNOWN : key;
            notice = conflict(binding);
            binding = null;
            save();
            return true;
        }
        if (SevenixClient.menuKey.matchesKey(input)) {
            close();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            scrollRow = 0;
            return true;
        }
        // Search reads key presses directly, so it does not depend on text input events.
        char typed = key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z ? (char) ('a' + key - GLFW.GLFW_KEY_A)
                : key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9 ? (char) ('0' + key - GLFW.GLFW_KEY_0)
                : key == GLFW.GLFW_KEY_SPACE ? ' ' : 0;
        if (typed != 0 && search.length() < 24) {
            search += typed;
            settingsTab = false;
            scrollRow = 0;
            return true;
        }
        return super.keyPressed(input);
    }

    private static String conflict(Module changed) {
        if (changed.key == GLFW.GLFW_KEY_UNKNOWN) return "";
        for (Module other : Modules.ALL) {
            if (other != changed && other.key == changed.key) return "Key also used by " + other.name;
        }
        return "";
    }

    private void save() {
        Config.save();
        gui.save();
    }

    @Override
    public void close() {
        save();
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
