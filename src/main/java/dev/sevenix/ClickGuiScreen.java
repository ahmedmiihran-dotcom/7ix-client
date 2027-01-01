package dev.sevenix;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.BiConsumer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** The menu: a floating category dock over a card grid, on a 460x310 canvas scaled to fit the screen. */
public final class ClickGuiScreen extends Screen {
    private static final int W = 460;
    private static final int H = 310;
    private static final int PANEL = 0xF0101014;
    private static final int CARD = 0xFF222228;
    private static final int SOFT = 0xFF30303A;
    private static final int TRACK = 0xFF4A4A52;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8C8C96;
    private static final int COLUMNS = 4;
    private static final int ROWS = 3;
    private static final int[] SWATCHES = {0xFFFFFFFF, 0xFFFF2E55, 0xFFFF9F43, 0xFFFFD93D,
            0xFF3DDC97, 0xFF4DB8FF, 0xFF9B7BFF};
    private static final Module.Category[] TABS = Module.Category.values();

    private record Hit(int x, int y, int w, int h, Runnable left, Runnable right) {}
    private record Drag(int x, int y, int w, int h, BiConsumer<Float, Float> set) {}

    private final GuiSettings gui = GuiSettings.get();
    private final List<Hit> hits = new ArrayList<>();
    private final List<Drag> drags = new ArrayList<>();
    /** Animated values, such as knob positions, gliding towards their targets. */
    private final Map<String, Float> glide = new HashMap<>();
    private long lastFrame = System.currentTimeMillis();
    private float step = 1f;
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
    /** Hue, saturation and brightness of the colour being edited, so the cursor does not jump on greys. */
    private final float[] picked = new float[3];
    private String pickedFor = "";
    private int pickedColor;

    private final Screen parent;

    public ClickGuiScreen() {
        this(null);
    }

    /** With a parent (the title screen), closing the menu goes back to it. */
    public ClickGuiScreen(Screen parent) {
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
        long now = System.currentTimeMillis();
        step = Math.min(1f, (now - lastFrame) / 70f);
        lastFrame = now;

        c.getMatrices().pushMatrix();
        c.getMatrices().translate(originX, originY);
        c.getMatrices().scale(unit, unit);
        dock(c);
        Draw.round(c, 17, 41, 426, 262, 19,
                withAlpha(gui.accent, Math.round(gui.glow * 60 * (1f - clearness()))));
        Draw.round(c, 20, 44, 420, 256, 16, panel(PANEL));
        if (settingsTab) {
            settingsPage(c);
        } else if (selected != null) {
            optionsPage(c, selected);
        } else {
            gridPage(c);
        }
        if (!notice.isEmpty()) text(c, notice, 34, 287, MUTED);
        c.getMatrices().popMatrix();
    }

    // ---- top dock

    private void dock(DrawContext c) {
        int activeWidth = settingsTab ? Draw.width(font(), "Settings") + 30
                : Draw.width(font(), label(category)) + 30;
        int total = TABS.length * 30 + activeWidth + 12;
        int x = (W - total) / 2;
        Draw.round(c, x, 6, total, 30, 15, panel(PANEL));
        x += 6;
        for (int i = 0; i <= TABS.length; i++) {
            boolean gear = i == TABS.length;
            Module.Category tab = gear ? null : TABS[i];
            boolean active = gear ? settingsTab : !settingsTab && tab == category;
            String name = gear ? "Settings" : label(tab);
            String icon = gear ? "settings" : tab.name().toLowerCase(Locale.ROOT);
            int w = active ? activeWidth : 30;
            if (active) {
                float left = glide("dockX", x);
                float pill = glide("dockW", w);
                c.getMatrices().pushMatrix();
                c.getMatrices().translate(left, 10f);
                Draw.round(c, -2, -2, Math.round(pill) + 4, 26, 13, withAlpha(gui.accent, 70));
                Draw.round(c, 0, 0, Math.round(pill), 22, 11, gui.accent);
                c.getMatrices().popMatrix();
                Draw.icon(c, icon, x + 8, 15, 12, WHITE);
                text(c, name, x + 23, 17, WHITE);
            } else {
                Draw.icon(c, icon, x + 9, 15, 12, MUTED);
            }
            hit(x, 8, w, 26, () -> {
                selected = null;
                binding = null;
                search = "";
                scrollRow = 0;
                settingsTab = gear;
                if (!gear) category = tab;
            });
            x += w;
        }
    }

    // ---- card grid

    private void gridPage(DrawContext c) {
        List<Module> list = visible();
        big(c, search.isEmpty() ? label(category) : "Results", 34, 53, 13, WHITE);
        long on = list.stream().filter(m -> m.enabled).count();
        text(c, on + " of " + list.size() + " enabled", 34, 72, MUTED);

        Draw.round(c, 312, 57, 114, 18, 9, panel(SOFT));
        text(c, search.isEmpty() ? "Type to search" : Draw.trim(font(), search, 84) + "_", 322, 62,
                search.isEmpty() ? MUTED : WHITE);
        if (!search.isEmpty()) {
            text(c, "x", 414, 62, WHITE);
            hit(408, 57, 18, 18, () -> search = "");
        }

        int rows = (list.size() + COLUMNS - 1) / COLUMNS;
        scrollRow = Math.max(0, Math.min(scrollRow, rows - ROWS));
        if (list.isEmpty()) text(c, "No results", 34, 92, MUTED);
        for (int i = scrollRow * COLUMNS; i < Math.min(list.size(), (scrollRow + ROWS) * COLUMNS); i++) {
            card(c, list.get(i), 34 + (i % COLUMNS) * 100, 86 + (i / COLUMNS - scrollRow) * 66);
        }
        if (notice.isEmpty()) {
            String hint = rows > ROWS ? "Right-click for options  |  Scroll for more" : "Right-click for options";
            text(c, hint, (W - Draw.width(font(), hint)) / 2, 287, MUTED);
        }
    }

    private void card(DrawContext c, Module m, int x, int y) {
        float lit = glide("card:" + m.id, m.enabled ? 1f : 0f);
        Draw.round(c, x, y, 92, 60, 10, panel(mix(CARD, gui.accent, lit * 0.16f)));
        Draw.round(c, x + 8, y + 8, 20, 20, 6, mix(0xFF34343C, gui.accent, lit));
        Draw.icon(c, m.category.name().toLowerCase(Locale.ROOT), x + 12, y + 12, 12, WHITE);
        toggle(c, "sw:" + m.id, x + 62, y + 12, m.enabled);
        text(c, Draw.trim(font(), m.name, 80), x + 8, y + 34, WHITE);
        text(c, m.enabled ? "Enabled" : "Disabled", x + 8, y + 46,
                m.enabled ? mix(gui.accent, WHITE, 0.35f) : MUTED);
        hit(x, y, 92, 60, m::toggle, () -> select(m));
    }

    private void select(Module m) {
        selected = m;
        editBackground = false;
        binding = null;
        pickedFor = "";
    }

    // ---- one module's options

    /** HUD elements that draw no text of their own, so only their background has a colour. */
    private static boolean backgroundOnly(Module m) {
        return m.id.equals("inventory") || m.id.equals("ukuarmor");
    }

    private void optionsPage(DrawContext c, Module m) {
        pill(c, 34, 54, 34, "Back", false, () -> selected = null);
        big(c, Draw.trim(font(), m.name, 108), 76, 52, 12, WHITE);
        text(c, Draw.trim(font(), m.description, 188), 34, 74, MUTED);

        String key = binding == m ? "Press a key" : "Key: " + keyName(m.key);
        pill(c, 34, 92, 120, Draw.trim(font(), key, 112), binding == m, () -> {
            binding = m;
            notice = "Esc clears the key";
        });
        pill(c, 160, 92, 54, "Reset", false, () -> {
            m.reset();
            pickedFor = "";
        });
        pill(c, 34, 112, 180, m.enabled ? "Enabled" : "Disabled", m.enabled, m::toggle);

        int y = 136;
        if (m.valueName != null) {
            float range = m.max - m.min;
            slider(c, 34, y, 180, m.valueName, String.format(Locale.ROOT, m.format, m.value),
                    (m.value - m.min) / range, t -> m.value = m.min + t * range);
            y += 26;
        }
        if (m.renderer != null) {
            slider(c, 34, y, 180, "Size", String.format(Locale.ROOT, "%.1fx", m.scale),
                    (m.scale - 0.5f) / 2.5f, t -> m.scale = 0.5f + t * 2.5f);
            y += 28;
        }
        if (!m.usesColor) return;

        boolean hud = m.renderer != null;
        boolean back = hud && (editBackground || backgroundOnly(m));
        if (hud && !backgroundOnly(m)) {
            pill(c, 34, y, 87, "Text colour", !back, () -> editBackground = false);
            pill(c, 127, y, 87, "Background", back, () -> editBackground = true);
            y += 20;
        }
        if (hud) {
            pill(c, 34, y, 87, m.background ? "Panel: on" : "Panel: off", false, () -> m.background = !m.background);
            if (!backgroundOnly(m)) {
                pill(c, 127, y, 87, "Rainbow", m.rainbow, () -> m.rainbow = !m.rainbow);
            }
        }
        picker(c, m, back);
    }

    private void picker(DrawContext c, Module m, boolean back) {
        int current = back ? m.bgColor : m.color;
        int alpha = current >>> 24;
        String target = m.id + (back ? ":back" : ":text");
        if (!target.equals(pickedFor) || pickedColor != current) {
            Color.RGBtoHSB(current >> 16 & 255, current >> 8 & 255, current & 255, picked);
            pickedFor = target;
            pickedColor = current;
        }
        Consumer<Integer> set = value -> {
            if (back) {
                m.bgColor = value;
                m.background = true;
            } else {
                m.color = value;
                m.rainbow = false;
            }
            pickedColor = value;
        };
        Runnable fromPicked = () -> set.accept((alpha << 24)
                | (Color.HSBtoRGB(picked[0], picked[1], picked[2]) & 0xFFFFFF));

        // Smooth square: the pure hue, faded to white on the left and to black at the bottom.
        int x = 236;
        int y = 54;
        image(c, "sv_base", x, y, 190, 150, 0xFF000000 | Color.HSBtoRGB(picked[0], 1f, 1f));
        image(c, "sv_white", x, y, 190, 150, WHITE);
        image(c, "sv_black", x, y, 190, 150, WHITE);
        ring(c, x + picked[1] * 190, y + (1 - picked[2]) * 150, current);
        drags.add(new Drag(x, y, 190, 150, (u, v) -> {
            picked[1] = u;
            picked[2] = 1 - v;
            fromPicked.run();
        }));

        image(c, "hue", x, y + 160, 190, 8, WHITE);
        ring(c, x + picked[0] * 190, y + 164, Color.HSBtoRGB(picked[0], 1f, 1f));
        drags.add(new Drag(x, y + 157, 190, 14, (u, v) -> {
            picked[0] = Math.min(u, 0.999f);
            picked[1] = Math.max(picked[1], 0.6f);
            picked[2] = Math.max(picked[2], 0.6f);
            fromPicked.run();
        }));

        for (int i = 0; i < SWATCHES.length; i++) {
            int swatch = SWATCHES[i];
            int left = x + i * 29;
            Draw.round(c, left, y + 178, 14, 14, 7, swatch);
            hit(left, y + 178, 14, 14, () -> set.accept((alpha << 24) | (swatch & 0xFFFFFF)));
        }
        if (m.renderer != null) {
            slider(c, x, y + 202, 190, "Opacity", alpha * 100 / 255 + "%", alpha / 255f,
                    t -> set.accept((Math.max(10, Math.round(t * 255)) << 24) | (current & 0xFFFFFF)));
        }
    }

    // ---- settings

    private void settingsPage(DrawContext c) {
        big(c, "Settings", 34, 52, 12, WHITE);

        box(c, 34, 74, 190, 40, "Open menu key");
        String key = bindingMenu ? "Press a key" : SevenixClient.menuKey.getBoundKeyLocalizedText().getString();
        pill(c, 42, 94, 110, key, bindingMenu, () -> bindingMenu = true);

        box(c, 34, 120, 190, 46, "Menu size");
        slider(c, 42, 140, 174, "Scale", Math.round(gui.scale * 100) + "%", (gui.scale - 0.6f) / 0.8f,
                t -> gui.scale = 0.6f + t * 0.8f);

        Module fov = Modules.get("fov");
        box(c, 34, 172, 190, 50, "Field of view");
        toggle(c, "sw:settingsfov", 192, 178, fov.enabled);
        hit(188, 174, 30, 18, fov::toggle);
        slider(c, 42, 194, 174, "FOV", Math.round(fov.value) + "", (fov.value - fov.min) / (fov.max - fov.min),
                t -> fov.value = fov.min + t * (fov.max - fov.min));

        box(c, 34, 228, 190, 52, "Profile");
        String[] names = {"default", "crystal", "practice"};
        for (int i = 0; i < names.length; i++) {
            int index = i;
            pill(c, 42 + i * 59, 252, 55, names[i], names[i].equals(Config.profile()), () -> {
                Config.select(index);
                selected = null;
            });
        }

        box(c, 236, 54, 190, 150, "Appearance");
        for (int i = 0; i < SWATCHES.length; i++) {
            int swatch = SWATCHES[i];
            Draw.round(c, 244 + i * 26, 74, 14, 14, 7, swatch);
            hit(244 + i * 26, 74, 14, 14, () -> gui.accent = swatch);
        }
        image(c, "hue", 244, 96, 174, 8, WHITE);
        drags.add(new Drag(244, 93, 174, 14, (u, v) -> gui.accent = 0xFF000000 | Color.HSBtoRGB(u, 0.82f, 1f)));
        slider(c, 244, 116, 174, "Transparency", Math.round(clearness() * 100) + "%", clearness(),
                t -> gui.transparency = t);
        slider(c, 244, 144, 174, "Glow", Math.round(gui.glow * 100) + "%", gui.glow, t -> gui.glow = t);
        pill(c, 244, 178, 174, "Reset to Blood Red", false, () -> gui.accent = 0xFFFF2E55);

        pill(c, 236, 212, 92, "Edit HUD", true, () -> client.setScreen(new HudEditorScreen(this)));
        pill(c, 334, 212, 92, "Reset layout", false, () -> Modules.ALL.forEach(Module::resetLayout));
        pill(c, 236, 232, 190, "Resource packs", false, () -> client.setScreen(new PackScreen(
                client.getResourcePackManager(), manager -> {
                    client.options.refreshResourcePacks(manager);
                    client.setScreen(this);
                }, client.getResourcePackDir(), Text.translatable("resourcePack.title"))));
        pill(c, 236, 252, 190, "Click trainer", false, () -> client.setScreen(new ClickTrainerScreen(this)));
    }

    // ---- widgets

    private float clearness() {
        return Math.max(0f, Math.min(1f, gui.transparency));
    }

    /** A background colour faded by the transparency setting; at 100% it is invisible. */
    private int panel(int color) {
        return withAlpha(color, Math.round((color >>> 24) * (1f - clearness())));
    }

    private float glide(String id, float target) {
        float shown = glide.getOrDefault(id, target);
        shown += (target - shown) * step;
        glide.put(id, shown);
        return shown;
    }

    private static int mix(int from, int to, float t) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 255;
            int b = to >> shift & 255;
            out |= Math.round(a + (b - a) * t) << shift;
        }
        return out;
    }

    private void box(DrawContext c, int x, int y, int w, int h, String title) {
        Draw.round(c, x, y, w, h, 9, panel(CARD));
        text(c, title, x + 8, y + 7, WHITE);
    }

    private void toggle(DrawContext c, String id, int x, int y, boolean on) {
        float t = glide(id, on ? 1f : 0f);
        Draw.round(c, x, y, 22, 11, 5, mix(TRACK, gui.accent, t));
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x + 2 + 11 * t, y + 2f);
        Draw.round(c, 0, 0, 7, 7, 3, WHITE);
        c.getMatrices().popMatrix();
    }

    private void slider(DrawContext c, int x, int y, int w, String name, String value, float t, Consumer<Float> set) {
        float shown = glide(name + ":" + x + ":" + y, Math.max(0f, Math.min(1f, t)));
        text(c, name, x, y, WHITE);
        text(c, value, x + w - Draw.width(font(), value), y, MUTED);
        Draw.round(c, x, y + 12, w, 4, 2, TRACK);
        Draw.round(c, x, y + 12, Math.max(4, Math.round(w * shown)), 4, 2, gui.accent);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x + (w - 8) * shown, y + 10f);
        Draw.round(c, 0, 0, 8, 8, 4, WHITE);
        c.getMatrices().popMatrix();
        drags.add(new Drag(x, y + 8, w, 12, (u, v) -> set.accept(u)));
    }

    /** The picker cursor, placed with fractions of a unit so that it moves smoothly. */
    private static void ring(DrawContext c, float x, float y, int color) {
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        Draw.round(c, -7, -7, 14, 14, 7, 0x50000000);
        Draw.round(c, -6, -6, 12, 12, 6, WHITE);
        Draw.round(c, -4, -4, 8, 8, 4, 0xFF000000 | color);
        c.getMatrices().popMatrix();
    }

    private static void image(DrawContext c, String name, int x, int y, int w, int h, int color) {
        Identifier id = Identifier.of("sevenix", "textures/gui/" + name + ".png");
        c.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, w, h, w, h, color);
    }

    private void pill(DrawContext c, int x, int y, int w, String label, boolean on, Runnable action) {
        Draw.round(c, x, y, w, 15, 6, on ? gui.accent : SOFT);
        text(c, label, x + (w - Draw.width(font(), label)) / 2, y + 4, WHITE);
        hit(x, y, w, 15, action);
    }

    /** A heading, drawn with the font rasterised for its larger size so that it stays sharp. */
    private void big(DrawContext c, String value, int x, int y, int size, int color) {
        float perUnit = unit * client.getWindow().getScaleFactor();
        float ratio = Draw.fontScale(size / 8f * perUnit) / perUnit;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(ratio, ratio);
        text(c, value, 0, 0, color);
        c.getMatrices().popMatrix();
        Draw.fontScale(perUnit);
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
        if (!settingsTab && selected == null) scrollRow -= (int) Math.signum(vertical);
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
        if (key == GLFW.GLFW_KEY_ESCAPE && selected != null) {
            selected = null;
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
            selected = null;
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
