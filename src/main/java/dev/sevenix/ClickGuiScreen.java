package dev.sevenix;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

/** The menu, laid out on a 460x310 canvas that is scaled to fit the screen. */
public final class ClickGuiScreen extends Screen {
    private static final int W = 460;
    private static final int H = 310;
    private static final int WINDOW = 0xFF1B1B1F;
    private static final int RAIL = 0xFF141417;
    private static final int CARD = 0xFF2A2A30;
    private static final int SOFT = 0xFF3B3B43;
    private static final int TRACK = 0xFF55555E;
    private static final int ON = 0xFF2E9E5B;
    private static final int OFF = 0xFFA83A45;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFFA8A8B2;
    private static final int ROWS = 4;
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
    /** Where each slider's knob is drawn; it glides towards the real value. */
    private final Map<String, Float> glide = new HashMap<>();
    private long lastFrame = System.currentTimeMillis();
    private float step = 1f;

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
        long now = System.currentTimeMillis();
        step = Math.min(1f, (now - lastFrame) / 70f);
        lastFrame = now;
        Draw.round(c, -3, -3, W + 6, H + 6, 13, withAlpha(gui.accent,
                Math.round(gui.glow * 110 * (1f - clearness()))));
        Draw.round(c, 0, 0, W, H, 10, panel(WINDOW));
        header(c);
        rail(c);
        if (settingsTab) {
            settingsPage(c);
        } else {
            modulePage(c);
        }
        c.getMatrices().popMatrix();
    }

    private float clearness() {
        return Math.max(0f, Math.min(1f, gui.transparency));
    }

    /** A background colour faded by the transparency setting; at 100% it is invisible. */
    private int panel(int color) {
        return withAlpha(color, Math.round((color >>> 24) * (1f - clearness())));
    }

    private void header(DrawContext c) {
        Draw.round(c, 4, 4, W - 8, 28, 7, panel(RAIL));
        Draw.icon(c, "logo", 10, 8, 20, gui.accent);
        text(c, "REXCESS1VE", 34, 14, WHITE);
        tab(c, 150, "MODS", !settingsTab, () -> settingsTab = false);
        tab(c, 210, "SETTINGS", settingsTab, () -> {
            settingsTab = true;
            selected = null;
        });
        Draw.round(c, 322, 10, 124, 16, 5, panel(CARD));
        text(c, search.isEmpty() ? "Type to search" : Draw.trim(font(), search, 96) + "_", 329, 14,
                search.isEmpty() ? MUTED : WHITE);
        if (!search.isEmpty()) {
            text(c, "x", 436, 14, WHITE);
            hit(432, 10, 14, 16, () -> search = "");
        }
    }

    private void tab(DrawContext c, int x, String name, boolean on, Runnable action) {
        text(c, name, x + (54 - Draw.width(font(), name)) / 2, 14, on ? WHITE : MUTED);
        if (on) c.fill(x + 8, 27, x + 46, 29, gui.accent);
        hit(x, 8, 54, 22, action);
    }

    private void rail(DrawContext c) {
        Draw.round(c, 4, 36, 80, H - 40, 7, panel(RAIL));
        for (int i = 0; i < TABS.length; i++) {
            Module.Category tab = TABS[i];
            int y = 40 + i * 25;
            boolean active = !settingsTab && tab == category && search.isEmpty();
            if (active) Draw.round(c, 8, y, 72, 22, 5, gui.accent);
            Draw.icon(c, tab.name().toLowerCase(Locale.ROOT), 12, y + 5, 12, active ? WHITE : MUTED);
            text(c, label(tab), 27, y + 7, active ? WHITE : MUTED);
            hit(8, y, 72, 22, () -> {
                category = tab;
                settingsTab = false;
                search = "";
                scrollRow = 0;
            });
        }
        button(c, 8, H - 24, 72, 16, "EDIT HUD", SOFT, () -> client.setScreen(new HudEditorScreen(this)));
    }

    private int columns() {
        return selected == null ? 4 : 2;
    }

    private void modulePage(DrawContext c) {
        List<Module> list = visible();
        int columns = columns();
        int cardWidth = selected == null ? 86 : 103;
        int rows = (list.size() + columns - 1) / columns;
        scrollRow = Math.max(0, Math.min(scrollRow, rows - ROWS));
        if (list.isEmpty()) text(c, "No results", 92, 44, MUTED);
        for (int i = scrollRow * columns; i < Math.min(list.size(), (scrollRow + ROWS) * columns); i++) {
            card(c, list.get(i), 90 + (i % columns) * (cardWidth + 6), 36 + (i / columns - scrollRow) * 65,
                    cardWidth);
        }
        String footer = !notice.isEmpty() ? notice
                : rows > ROWS ? "Scroll for more" : "";
        text(c, footer, 92, H - 12, MUTED);
        if (selected != null) side(c);
    }

    private void card(DrawContext c, Module m, int x, int y, int w) {
        Draw.round(c, x, y, w, 60, 7, panel(CARD));
        if (m == selected) c.fill(x + 8, y, x + w - 8, y + 2, gui.accent);
        Draw.icon(c, m.category.name().toLowerCase(Locale.ROOT), x + w / 2 - 7, y + 5, 14,
                m.enabled ? WHITE : MUTED);
        String name = Draw.trim(font(), m.name, w - 8);
        text(c, name, x + (w - Draw.width(font(), name)) / 2, y + 22, WHITE);
        button(c, x + 4, y + 33, w - 8, 11, "OPTIONS", SOFT, () -> select(m));
        button(c, x + 4, y + 46, w - 8, 11, m.enabled ? "ENABLED" : "DISABLED", m.enabled ? ON : OFF, m::toggle);
        // Right-clicking anywhere on the card also opens its options.
        hits.add(0, new Hit(x, y, w, 60, () -> {}, () -> select(m)));
    }

    private void button(DrawContext c, int x, int y, int w, int h, String name, int color, Runnable action) {
        Draw.round(c, x, y, w, h, 3, color);
        text(c, name, x + (w - Draw.width(font(), name)) / 2, y + (h - 8) / 2, WHITE);
        hit(x, y, w, h, action);
    }

    private void select(Module m) {
        selected = m;
        editBackground = false;
        binding = null;
    }

    private void side(DrawContext c) {
        Draw.round(c, 308, 36, 144, H - 40, 7, panel(RAIL));
        Module m = selected;
        text(c, Draw.trim(font(), m.name, 112), 316, 43, WHITE);
        text(c, "x", 437, 43, WHITE);
        hit(433, 40, 14, 14, () -> selected = null);
        String key = binding == m ? "Press a key" : "Key: " + keyName(m.key);
        pill(c, 316, 58, 82, Draw.trim(font(), key, 76), false, () -> {
            binding = m;
            notice = "Esc clears the key";
        });
        pill(c, 402, 58, 40, "Reset", false, m::reset);
        int y = 78;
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
        box(c, 90, 36, 178, 44, "Open menu key");
        String key = bindingMenu ? "Press a key" : SevenixClient.menuKey.getBoundKeyLocalizedText().getString();
        pill(c, 98, 60, 110, key, bindingMenu, () -> bindingMenu = true);

        box(c, 90, 86, 178, 48, "Menu size");
        slider(c, 98, 106, 162, "Scale", Math.round(gui.scale * 100) + "%", (gui.scale - 0.6f) / 0.8f,
                t -> gui.scale = 0.6f + t * 0.8f);

        Module fov = Modules.get("fov");
        box(c, 90, 140, 178, 52, "Field of view");
        toggle(c, 240, 146, fov.enabled);
        hit(236, 142, 30, 18, fov::toggle);
        slider(c, 98, 164, 162, "FOV", Math.round(fov.value) + "", (fov.value - fov.min) / (fov.max - fov.min),
                t -> fov.value = fov.min + t * (fov.max - fov.min));

        box(c, 90, 198, 178, 42, "HUD layout");
        pill(c, 98, 220, 78, "Edit HUD", true, () -> client.setScreen(new HudEditorScreen(this)));
        pill(c, 182, 220, 78, "Reset layout", false, () -> Modules.ALL.forEach(Module::resetLayout));

        box(c, 90, 246, 178, 44, "Profile");
        String[] names = {"default", "crystal", "practice"};
        for (int i = 0; i < names.length; i++) {
            int index = i;
            pill(c, 98 + i * 55, 268, 52, names[i], names[i].equals(Config.profile()), () -> {
                Config.select(index);
                selected = null;
            });
        }

        box(c, 274, 36, 178, 156, "Appearance");
        for (int i = 0; i < SWATCHES.length; i++) {
            int swatch = SWATCHES[i];
            Draw.round(c, 282 + i * 24, 56, 13, 13, 6, swatch);
            hit(282 + i * 24, 56, 13, 13, () -> gui.accent = swatch);
        }
        for (int i = 0; i < 162; i++) {
            c.fill(282 + i, 78, 283 + i, 86, 0xFF000000 | Color.HSBtoRGB(i / 161f, 0.82f, 1f));
        }
        drags.add(new Drag(282, 76, 162, 12, (u, v) -> gui.accent = 0xFF000000 | Color.HSBtoRGB(u, 0.82f, 1f)));
        slider(c, 282, 100, 162, "Transparency", Math.round(clearness() * 100) + "%", clearness(),
                t -> gui.transparency = t);
        slider(c, 282, 130, 162, "Glow", Math.round(gui.glow * 100) + "%", gui.glow, t -> gui.glow = t);
        pill(c, 282, 166, 162, "Reset to Blood Red", false, () -> gui.accent = 0xFFFF2E55);

        pill(c, 274, 200, 178, "Resource packs", false, () -> client.setScreen(new PackScreen(
                client.getResourcePackManager(), manager -> {
                    client.options.refreshResourcePacks(manager);
                    client.setScreen(this);
                }, client.getResourcePackDir(), Text.translatable("resourcePack.title"))));
        pill(c, 274, 220, 178, "Click trainer", false, () -> client.setScreen(new ClickTrainerScreen(this)));
        if (!notice.isEmpty()) text(c, notice, 92, H - 12, MUTED);
    }

    private void box(DrawContext c, int x, int y, int w, int h, String title) {
        Draw.round(c, x, y, w, h, 7, panel(CARD));
        text(c, title, x + 8, y + 7, WHITE);
    }

    private void toggle(DrawContext c, int x, int y, boolean on) {
        Draw.round(c, x, y, 20, 10, 5, on ? gui.accent : TRACK);
        Draw.round(c, x + (on ? 11 : 1), y + 1, 8, 8, 4, WHITE);
    }

    private void slider(DrawContext c, int x, int y, int w, String name, String value, float t, Consumer<Float> set) {
        float clamped = Math.max(0f, Math.min(1f, t));
        text(c, name, x, y, WHITE);
        text(c, value, x + w - Draw.width(font(), value), y, MUTED);
        String id = name + ":" + x + ":" + y;
        float shown = glide.getOrDefault(id, clamped);
        shown += (clamped - shown) * step;
        glide.put(id, shown);
        Draw.round(c, x, y + 12, w, 4, 2, TRACK);
        Draw.round(c, x, y + 12, Math.max(4, Math.round(w * shown)), 4, 2, gui.accent);
        Draw.round(c, x + Math.round((w - 8) * shown), y + 10, 8, 8, 4, WHITE);
        drags.add(new Drag(x, y + 8, w, 12, (u, v) -> set.accept(u)));
    }

    private static void ring(DrawContext c, int x, int y, int color) {
        Draw.round(c, x - 5, y - 5, 10, 10, 5, WHITE);
        Draw.round(c, x - 3, y - 3, 6, 6, 3, 0xFF000000 | color);
    }

    private void pill(DrawContext c, int x, int y, int w, String label, boolean on, Runnable action) {
        Draw.round(c, x, y, w, 14, 4, on ? gui.accent : SOFT);
        text(c, label, x + (w - Draw.width(font(), label)) / 2, y + 3, WHITE);
        hit(x, y, w, 14, action);
    }

    private net.minecraft.client.font.TextRenderer font() {
        return textRenderer;
    }

    private void text(DrawContext c, String value, int x, int y, int color) {
        Draw.text(c, textRenderer, value, x, y, color, clearness() > 0.4f);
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
