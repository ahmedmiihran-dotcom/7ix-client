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
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8C8C96;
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
    private boolean packsTab;
    private boolean studio;
    private int studioGroup;
    private boolean customizeTab;
    /** Which menu colour the Customize picker edits: accent, background, cards or text. */
    private int colourTarget;
    private Module selected;
    private Module binding;
    private boolean bindingMenu;
    /** Which colour of a HUD element is being edited: 0 text, 1 background, 2 pressed key. */
    private int colourTab;
    /** True while the Custom Name text is being typed. */
    private boolean typing;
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
        shifted(c, gui.dockBottom ? 268 : 0, () -> dock(c));
        shifted(c, gui.dockBottom ? -34 : 0, () -> page(c));
        c.getMatrices().popMatrix();
    }

    /** Draws something moved up or down, moving what can be clicked along with it. */
    private void shifted(DrawContext c, int dy, Runnable draw) {
        int firstHit = hits.size();
        int firstDrag = drags.size();
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(0f, dy);
        draw.run();
        c.getMatrices().popMatrix();
        for (int i = firstHit; i < hits.size(); i++) {
            Hit h = hits.get(i);
            hits.set(i, new Hit(h.x(), h.y() + dy, h.w(), h.h(), h.left(), h.right()));
        }
        for (int i = firstDrag; i < drags.size(); i++) {
            Drag d = drags.get(i);
            drags.set(i, new Drag(d.x(), d.y() + dy, d.w(), d.h(), d.set()));
        }
    }

    private void page(DrawContext c) {
        Draw.round(c, 17, 41, 426, 262, radius(19),
                withAlpha(gui.accent, Math.round(gui.glow * 60 * (1f - clearness()))));
        Draw.round(c, 20, 44, 420, 256, radius(16), panel(gui.background));
        if (packsTab) {
            packsPage(c);
        } else if (settingsTab) {
            settingsPage(c);
        } else if (selected != null) {
            optionsPage(c, selected);
        } else {
            gridPage(c);
        }
        if (!notice.isEmpty()) text(c, notice, 34, 287, MUTED);
    }

    // ---- top dock

    private void dock(DrawContext c) {
        String activeName = packsTab ? "Packs" : settingsTab ? "Settings" : label(category);
        int activeWidth = Draw.width(font(), activeName) + 30;
        int total = (TABS.length + 1) * 30 + activeWidth + 12;
        int x = (W - total) / 2;
        Draw.round(c, x, 6, total, 30, radius(15), panel(gui.background));
        x += 6;
        for (int i = 0; i <= TABS.length + 1; i++) {
            boolean packs = i == TABS.length;
            boolean gear = i == TABS.length + 1;
            Module.Category tab = packs || gear ? null : TABS[i];
            boolean active = packs ? packsTab : gear ? settingsTab && !packsTab
                    : !settingsTab && !packsTab && tab == category;
            String name = packs ? "Packs" : gear ? "Settings" : label(tab);
            String icon = packs ? "packs" : gear ? "settings" : tab.name().toLowerCase(Locale.ROOT);
            int w = active ? activeWidth : 30;
            if (active) {
                float left = glide("dockX", x);
                float pill = glide("dockW", w);
                c.getMatrices().pushMatrix();
                c.getMatrices().translate(left, 10f);
                Draw.round(c, -2, -2, Math.round(pill) + 4, 26, radius(13), withAlpha(gui.accent, 70));
                Draw.round(c, 0, 0, Math.round(pill), 22, radius(11), gui.accent);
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
                packsTab = packs;
                studio = false;
                settingsTab = gear;
                if (tab != null) category = tab;
            });
            x += w;
        }
    }

    // ---- texture packs

    private void packsPage(DrawContext c) {
        if (studio) {
            studioPage(c);
            return;
        }
        big(c, "Texture Packs", 34, 53, 13, WHITE);
        text(c, "Switching a pack reloads textures", 34, 72, MUTED);
        pill(c, 340, 58, 86, "Open folder", true,
                () -> net.minecraft.util.Util.getOperatingSystem().open(client.getResourcePackDir()));
        pill(c, 192, 58, 88, "Texture Studio", true, () -> studio = true);
        pill(c, 286, 58, 50, "Rescan", false, () -> client.getResourcePackManager().scanPacks());

        List<Packs.Entry> list = Packs.list(client);
        int rows = (list.size() + 1) / 2;
        scrollRow = Math.max(0, Math.min(scrollRow, rows - 7));
        for (int i = scrollRow * 2; i < Math.min(list.size(), (scrollRow + 7) * 2); i++) {
            Packs.Entry pack = list.get(i);
            int x = 34 + (i % 2) * 198;
            int y = 88 + (i / 2 - scrollRow) * 27;
            boolean on = Packs.enabled(client, pack);
            Draw.round(c, x, y, 194, 23, radius(8), panel(on ? mix(gui.card, gui.accent, 0.16f) : gui.card));
            text(c, Draw.trim(font(), pack.name(), 150), x + 8, y + 7, WHITE);
            toggle(c, "pack:" + pack.id(), x + 164, y + 6, on);
            hit(x, y, 194, 23, () -> Packs.toggle(client, pack));
        }
        text(c, "Put your own .zip packs in the folder, then press Rescan", 34, 282, MUTED);
    }

    private void studioPage(DrawContext c) {
        big(c, "Texture Studio", 34, 53, 12, WHITE);
        TextureStudio.Group group = TextureStudio.GROUPS.get(studioGroup);
        for (int i = 0; i < TextureStudio.GROUPS.size(); i++) {
            int index = i;
            TextureStudio.Group each = TextureStudio.GROUPS.get(i);
            int y = 76 + i * 19;
            pill(c, 34, y, 108, each.name(), i == studioGroup, () -> {
                studioGroup = index;
                notice = "";
            });
            Integer tint = gui.tints.get(each.id());
            if (tint != null) Draw.round(c, 133, y + 4, 6, 6, 3, tint);
        }

        Integer chosen = gui.tints.get(group.id());
        Draw.round(c, 148, 90, 80, 92, radius(9), panel(gui.card));
        int[] pixels = TextureStudio.sample(client, group);
        for (int i = 0; i < pixels.length; i++) {
            int pixel = chosen == null ? pixels[i]
                    : TextureStudio.tint(pixels[i], chosen, TextureStudio.isTool(group));
            int px = 156 + (i % 16) * 4;
            int py = 98 + (i / 16) * 4;
            if (pixel >>> 24 != 0) c.fill(px, py, px + 4, py + 4, pixel);
        }
        text(c, "Preview", 188 - Draw.width(font(), "Preview") / 2, 168, MUTED);

        colourPanel(c, "tint:" + group.id(), chosen == null ? 0xFFFF2E55 : chosen,
                value -> gui.tints.put(group.id(), value | 0xFF000000));
        pill(c, 236, 256, 92, "Apply", true, () -> notice = TextureStudio.apply(client));
        pill(c, 334, 256, 92, "Original", false, () -> {
            gui.tints.remove(group.id());
            pickedFor = "";
            notice = "Press Apply to save";
        });
        pill(c, 34, 256, 108, "Back", false, () -> {
            studio = false;
            notice = "";
        });
    }

    // ---- card grid

    private void gridPage(DrawContext c) {
        List<Module> list = visible();
        big(c, search.isEmpty() ? label(category) : "Results", 34, 53, 13, WHITE);
        long on = list.stream().filter(m -> m.enabled).count();
        text(c, on + " of " + list.size() + " enabled", 34, 72, MUTED);

        Draw.round(c, 312, 57, 114, 18, radius(9), panel(soft()));
        text(c, search.isEmpty() ? "Type to search" : Draw.trim(font(), search, 84) + "_", 322, 62,
                search.isEmpty() ? MUTED : WHITE);
        if (!search.isEmpty()) {
            text(c, "x", 414, 62, WHITE);
            hit(408, 57, 18, 18, () -> search = "");
        }

        int columns = Math.max(3, Math.min(5, gui.columns));
        int cardWidth = (392 - (columns - 1) * 8) / columns;
        int rows = (list.size() + columns - 1) / columns;
        scrollRow = Math.max(0, Math.min(scrollRow, rows - ROWS));
        if (list.isEmpty()) text(c, "No results", 34, 92, MUTED);
        for (int i = scrollRow * columns; i < Math.min(list.size(), (scrollRow + ROWS) * columns); i++) {
            card(c, list.get(i), 34 + (i % columns) * (cardWidth + 8), 86 + (i / columns - scrollRow) * 66,
                    cardWidth);
        }
        if (notice.isEmpty()) {
            String hint = rows > ROWS ? "Right-click for options  |  Scroll for more" : "Right-click for options";
            text(c, hint, (W - Draw.width(font(), hint)) / 2, 287, MUTED);
        }
    }

    private void card(DrawContext c, Module m, int x, int y, int w) {
        float lit = glide("card:" + m.id, m.enabled ? 1f : 0f);
        Draw.round(c, x, y, w, 60, radius(10), panel(mix(gui.card, gui.accent, lit * 0.16f)));
        Draw.round(c, x + 8, y + 8, 20, 20, radius(6), mix(soft(), gui.accent, lit));
        Draw.icon(c, m.category.name().toLowerCase(Locale.ROOT), x + 12, y + 12, 12, WHITE);
        toggle(c, "sw:" + m.id, x + w - 30, y + 12, m.enabled);
        text(c, Draw.trim(font(), m.name, w - 12), x + 8, y + 34, WHITE);
        text(c, m.enabled ? "Enabled" : "Disabled", x + 8, y + 46,
                m.enabled ? mix(gui.accent, WHITE, 0.35f) : MUTED);
        hit(x, y, w, 60, m::toggle, () -> select(m));
    }

    private void select(Module m) {
        selected = m;
        colourTab = 0;
        typing = false;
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
        boolean words = hud && !backgroundOnly(m);
        boolean keys = m.id.equals("keys");
        if (words) {
            fontPill(c, m, y);
            y += 19;
        }
        int tab = !hud ? 0 : backgroundOnly(m) ? 1 : colourTab;
        if (words) {
            String[] names = keys ? new String[] {"Text", "Back", "Pressed"} : new String[] {"Text colour", "Background"};
            int each = (180 - (names.length - 1) * 4) / names.length;
            for (int i = 0; i < names.length; i++) {
                int index = i;
                pill(c, 34 + i * (each + 4), y, each, names[i], tab == i, () -> colourTab = index);
            }
            y += 19;
        }
        if (hud) {
            pill(c, 34, y, 88, m.background ? "Panel: on" : "Panel: off", false, () -> m.background = !m.background);
            if (words) pill(c, 126, y, 88, "Rainbow", m.rainbow, () -> m.rainbow = !m.rainbow);
            y += 19;
        }
        if (m.id.equals("watermark")) {
            String shown = typing ? m.label + "_" : "Name: " + m.label;
            pill(c, 34, y, 180, Draw.trim(font(), shown, 172), typing, () -> {
                typing = true;
                notice = "Type your name, then press Enter";
            });
        }
        if (words) preview(c, m);
        if (m.id.equals("hitcolor")) hitPreview(c, m);
        if (m.id.equals("foodhighlight")) foodPreview(c, m);
        picker(c, m, tab);
    }

    /** Left-click for the next font, right-click for the one before. The label is written in that font. */
    private void fontPill(DrawContext c, Module m, int y) {
        int count = Draw.FAMILIES.length;
        int index = Math.max(0, Math.min(count - 1, m.font));
        Draw.round(c, 34, y, 180, 15, radius(6), soft());
        text(c, "<", 41, y + 4, MUTED);
        text(c, ">", 203, y + 4, MUTED);
        Draw.family(index);
        String label = "Font: " + Draw.FAMILIES[index];
        text(c, label, 124 - Draw.width(font(), label) / 2, y + 4, WHITE);
        Draw.family(0);
        hit(34, y, 180, 15, () -> m.font = (index + 1) % count, () -> m.font = (index + count - 1) % count);
    }

    /** A live sample of the element: its font, text colour and panel colour. */
    private void preview(DrawContext c, Module m) {
        Draw.round(c, 34, 242, 180, 40, radius(9), panel(gui.card));
        text(c, "Preview", 40, 245, MUTED);
        int color = m.color;
        if (m.rainbow) {
            color = 0xFF000000 | Color.HSBtoRGB((System.currentTimeMillis() % 4000L) / 4000f, 0.75f, 1f);
        }
        String sample = !m.id.equals("watermark") ? m.name + " 123"
                : m.label.isBlank() ? Module.DEFAULT_LABEL : m.label;
        float perUnit = unit * client.getWindow().getScaleFactor();
        Draw.family(m.font);
        float ratio = Draw.fontScale(1.5f * perUnit) / perUnit;
        sample = Draw.trim(font(), sample, (int) (164 / ratio));
        int width = Draw.width(font(), sample);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(124 - width * ratio / 2f, 258f);
        c.getMatrices().scale(ratio, ratio);
        if (m.background) Draw.round(c, -4, -3, width + 8, 14, 5, m.bgColor);
        Draw.text(c, textRenderer, sample, 0, 0, color);
        c.getMatrices().popMatrix();
        Draw.family(0);
        Draw.fontScale(perUnit);
    }

    /** Two blocky figures: as normal, and as they look at the moment of a hit. */
    private void hitPreview(DrawContext c, Module m) {
        Draw.round(c, 34, 136, 180, 146, radius(9), panel(gui.card));
        figure(c, 59, 0);
        figure(c, 149, m.color);
        text(c, "Normal", 75 - Draw.width(font(), "Normal") / 2, 266, MUTED);
        text(c, "Hit", 165 - Draw.width(font(), "Hit") / 2, 266, MUTED);
    }

    private void figure(DrawContext c, int x, int tint) {
        int skin = 0xFFC68E6E;
        int shirt = 0xFF2F9E9E;
        int legs = 0xFF3B3F8F;
        int[][] parts = {
            {8, 146, 16, 16, skin}, {8, 146, 16, 5, 0xFF4A3121},
            {12, 154, 3, 2, 0xFF3B3F8F}, {17, 154, 3, 2, 0xFF3B3F8F},
            {8, 162, 16, 48, shirt}, {0, 162, 8, 48, skin}, {24, 162, 8, 48, skin},
            {0, 162, 8, 14, shirt}, {24, 162, 8, 14, shirt},
            {8, 210, 8, 48, legs}, {16, 210, 8, 48, 0xFF363A83}};
        float strength = (tint >>> 24) / 255f;
        for (int[] p : parts) {
            c.fill(x + p[0], p[1], x + p[0] + p[2], p[1] + p[3], mix(p[4], tint, strength));
        }
    }

    /** A sample hunger bar: half full, some saturation, and a piece of food in hand. */
    private void foodPreview(DrawContext c, Module m) {
        Draw.round(c, 34, 136, 180, 70, radius(9), panel(gui.card));
        text(c, "Preview", 40, 141, MUTED);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(43f, 162f);
        c.getMatrices().scale(2f, 2f);
        for (int i = 0; i < 10; i++) {
            int x = 81 - i * 8 - 9;
            c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla("hud/food_empty"), x, 0, 9, 9);
            if (i < 5) {
                c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla("hud/food_full"), x, 0, 9, 9);
            }
        }
        FoodHighlight.draw(c, 81, 0, 10, 6f, 6, 7f, m.color);
        c.getMatrices().popMatrix();
    }

    private void picker(DrawContext c, Module m, int tab) {
        int current = tab == 1 ? m.bgColor : tab == 2
                ? (m.pressedColor != 0 ? m.pressedColor : gui.accent) : m.color;
        int alpha = current >>> 24;
        Consumer<Integer> set = value -> {
            if (tab == 1) {
                m.bgColor = value;
                m.background = true;
            } else if (tab == 2) {
                m.pressedColor = value;
            } else {
                m.color = value;
                m.rainbow = false;
            }
        };
        colourPanel(c, m.id + ":" + tab, current, set);
        if (m.renderer != null || m.id.equals("hitcolor") || m.id.equals("foodhighlight")) {
            slider(c, 236, 256, 190, "Opacity", alpha * 100 / 255 + "%", alpha / 255f,
                    t -> set.accept((Math.round(t * 255) << 24) | (current & 0xFFFFFF)));
        }
    }

    /** The saturation square, hue bar and swatches. The colour keeps the opacity it already has. */
    private void colourPanel(DrawContext c, String target, int current, Consumer<Integer> apply) {
        int alpha = current >>> 24;
        if (!target.equals(pickedFor) || pickedColor != current) {
            Color.RGBtoHSB(current >> 16 & 255, current >> 8 & 255, current & 255, picked);
            pickedFor = target;
            pickedColor = current;
        }
        Consumer<Integer> set = value -> {
            apply.accept(value);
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
    }

    // ---- settings

    private void settingsPage(DrawContext c) {
        big(c, "Settings", 34, 52, 12, WHITE);
        pill(c, 94, 54, 62, "General", !customizeTab, () -> customizeTab = false);
        pill(c, 160, 54, 62, "Customize", customizeTab, () -> customizeTab = true);
        if (customizeTab) {
            customizePage(c);
            return;
        }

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

        box(c, 236, 74, 190, 130, "Make the menu yours");
        text(c, "Colours, layout, corners,", 244, 96, MUTED);
        text(c, "see-through and glow.", 244, 108, MUTED);
        pill(c, 244, 128, 174, "Open Customize", true, () -> customizeTab = true);
        pill(c, 236, 212, 92, "Edit HUD", true, () -> client.setScreen(new HudEditorScreen(this)));
        pill(c, 334, 212, 92, "Reset layout", false, () -> Modules.ALL.forEach(Module::resetLayout));
        pill(c, 236, 232, 190, "Resource packs", false, () -> client.setScreen(new PackScreen(
                client.getResourcePackManager(), manager -> {
                    client.options.refreshResourcePacks(manager);
                    client.setScreen(this);
                }, client.getResourcePackDir(), Text.translatable("resourcePack.title"))));
        pill(c, 236, 252, 190, "Click trainer", false, () -> client.setScreen(new ClickTrainerScreen(this)));
    }

    private void customizePage(DrawContext c) {
        String[] targets = {"Accent", "Background", "Cards", "Text"};
        for (int i = 0; i < targets.length; i++) {
            int index = i;
            pill(c, 34 + (i % 2) * 96, 76 + (i / 2) * 19, 92, targets[i], colourTarget == i,
                    () -> colourTarget = index);
        }

        text(c, "Cards per row", 34, 120, WHITE);
        for (int n = 3; n <= 5; n++) {
            int count = n;
            pill(c, 118 + (n - 3) * 35, 116, 32, Integer.toString(n), gui.columns == n, () -> gui.columns = count);
        }
        text(c, "Category bar", 34, 139, WHITE);
        pill(c, 118, 135, 49, "Top", !gui.dockBottom, () -> gui.dockBottom = false);
        pill(c, 171, 135, 51, "Bottom", gui.dockBottom, () -> gui.dockBottom = true);

        slider(c, 34, 158, 188, "Corners", Math.round(gui.corners * 100) + "%", gui.corners,
                t -> gui.corners = t);
        slider(c, 34, 184, 188, "Transparency", Math.round(clearness() * 100) + "%", clearness(),
                t -> gui.transparency = t);
        slider(c, 34, 210, 188, "Glow", Math.round(gui.glow * 100) + "%", gui.glow, t -> gui.glow = t);
        pill(c, 34, 242, 188, "Reset menu look", false, () -> {
            GuiSettings fresh = new GuiSettings();
            gui.accent = fresh.accent;
            gui.background = fresh.background;
            gui.card = fresh.card;
            gui.text = fresh.text;
            gui.columns = fresh.columns;
            gui.dockBottom = fresh.dockBottom;
            gui.corners = fresh.corners;
            gui.transparency = fresh.transparency;
            gui.glow = fresh.glow;
            pickedFor = "";
        });

        int current = switch (colourTarget) {
            case 1 -> gui.background;
            case 2 -> gui.card;
            case 3 -> gui.text;
            default -> gui.accent;
        };
        colourPanel(c, "menu:" + colourTarget, current, value -> {
            switch (colourTarget) {
                case 1 -> gui.background = value;
                case 2 -> gui.card = value;
                case 3 -> gui.text = value;
                default -> gui.accent = value;
            }
        });
    }

    // ---- widgets

    private float clearness() {
        return Math.max(0f, Math.min(1f, gui.transparency));
    }

    /** A background colour faded by the transparency setting; at 100% it is invisible. */
    private int panel(int color) {
        return withAlpha(color, Math.round((color >>> 24) * (1f - clearness())));
    }

    /** A corner radius scaled by the Corners setting. */
    private int radius(int base) {
        return Math.round(base * Math.max(0f, Math.min(1f, gui.corners)));
    }

    /** Buttons and tracks are lighter shades of the card colour. */
    private int soft() {
        return mix(gui.card, 0xFFFFFFFF, 0.08f);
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
        Draw.round(c, x, y, w, h, radius(9), panel(gui.card));
        text(c, title, x + 8, y + 7, WHITE);
    }

    private void toggle(DrawContext c, String id, int x, int y, boolean on) {
        float t = glide(id, on ? 1f : 0f);
        Draw.round(c, x, y, 22, 11, 5, mix(mix(gui.card, 0xFFFFFFFF, 0.2f), gui.accent, t));
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x + 2 + 11 * t, y + 2f);
        Draw.round(c, 0, 0, 7, 7, 3, WHITE);
        c.getMatrices().popMatrix();
    }

    private void slider(DrawContext c, int x, int y, int w, String name, String value, float t, Consumer<Float> set) {
        float shown = glide(name + ":" + x + ":" + y, Math.max(0f, Math.min(1f, t)));
        text(c, name, x, y, WHITE);
        text(c, value, x + w - Draw.width(font(), value), y, MUTED);
        Draw.round(c, x, y + 12, w, 4, 2, mix(gui.card, 0xFFFFFFFF, 0.2f));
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
        Draw.round(c, x, y, w, 15, radius(6), on ? gui.accent : soft());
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
        Draw.text(c, textRenderer, value, x, y, color == WHITE ? gui.text : color);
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
        if ((packsTab || !settingsTab) && selected == null) scrollRow -= (int) Math.signum(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (typing && selected != null) {
            typeName(selected, key, (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0);
            return true;
        }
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
            packsTab = false;
            selected = null;
            scrollRow = 0;
            return true;
        }
        return super.keyPressed(input);
    }

    private void typeName(Module m, int key, boolean shift) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) {
            typing = false;
            notice = "";
        } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!m.label.isEmpty()) m.label = m.label.substring(0, m.label.length() - 1);
        } else if (m.label.length() < 20) {
            if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) {
                m.label += (char) ((shift ? 'A' : 'a') + key - GLFW.GLFW_KEY_A);
            } else if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
                m.label += (char) ('0' + key - GLFW.GLFW_KEY_0);
            } else if (key == GLFW.GLFW_KEY_SPACE) {
                m.label += ' ';
            } else if (key == GLFW.GLFW_KEY_MINUS) {
                m.label += shift ? '_' : '-';
            } else if (key == GLFW.GLFW_KEY_PERIOD) {
                m.label += '.';
            }
        }
        save();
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
