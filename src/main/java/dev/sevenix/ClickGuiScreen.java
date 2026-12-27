package dev.sevenix;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Dashboard-style menu drawn on a fixed 460x290 canvas that is scaled to fit the screen. */
public final class ClickGuiScreen extends Screen {
    private static final int W = 460;
    private static final int H = 290;

    private static final int WINDOW = 0xFF4E181D;
    private static final int RAIL = 0xFF320D11;
    private static final int CARD = 0xFF3C1116;
    private static final int CARD_HOVER = 0xFF641F27;
    private static final int CORAL = 0xFFC0444A;
    private static final int RED = 0xFFE00035;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFFD0A8AA;
    private static final int CREAM = 0xFFFFF3C4;
    private static final int VIOLET = 0xFF7A63D8;
    private static final int[] COLORS = {0xFFFFFFFF, RED, 0xFFFFC857, 0xFF6EE7B7, 0xFF7DD3FC};

    /** 7x7 icons, one bit per pixel, in the order of Module.Category. */
    private static final int[][] ICONS = {
        {0x01, 0x02, 0x04, 0x48, 0x30, 0x30, 0x48}, // combat: blade
        {0x08, 0x1C, 0x3E, 0x7F, 0x3E, 0x1C, 0x08}, // crystal
        {0x48, 0x24, 0x12, 0x09, 0x12, 0x24, 0x48}, // movement: chevrons
        {0x1C, 0x1C, 0x1C, 0x00, 0x3E, 0x7F, 0x7F}, // player
        {0x00, 0x1C, 0x63, 0x49, 0x63, 0x1C, 0x00}, // visual: eye
        {0x7F, 0x41, 0x5D, 0x55, 0x5D, 0x41, 0x7F}, // render: frame
        {0x1C, 0x2A, 0x49, 0x7F, 0x49, 0x2A, 0x1C}, // world: globe
        {0x63, 0x77, 0x3E, 0x1C, 0x38, 0x70, 0x60}, // utility: tool
        {0x7F, 0x41, 0x41, 0x41, 0x7F, 0x08, 0x3E}, // hud: monitor
        {0x00, 0x00, 0x00, 0x6B, 0x00, 0x00, 0x00}  // misc: dots
    };

    private static final int[] BACKGROUNDS = {Theme.HUD_BACKGROUND, 0xFF000000, 0xB057000D,
            0xB0102A56, 0xB00F3D2E, 0xB03B1466, 0x60FFFFFF};

    private record Hit(int x, int y, int w, int h, Runnable left, Runnable right) {}

    private final List<Hit> hits = new ArrayList<>();
    private final Map<Module, Float> knobs = new HashMap<>();
    private Module.Category category = Module.Category.COMBAT;
    private Module selected;
    private Module binding;
    private String search = "";
    private String notice = "";
    private int scrollRow;
    private float open;
    private float unit = 1f;
    private float originX;
    private float originY;

    public ClickGuiScreen() {
        super(Text.literal("Rexcess1ve"));
    }

    private List<Module> visible() {
        String query = search.toLowerCase(Locale.ROOT);
        return Modules.ALL.stream()
                .filter(m -> query.isEmpty() ? m.category == category
                        : (m.name + " " + m.description + " " + label(m.category))
                                .toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    private static String label(Module.Category c) {
        return switch (c) {
            case CRYSTAL_PVP -> "Crystal PvP";
            case HUD -> "HUD";
            default -> c.name().charAt(0) + c.name().substring(1).toLowerCase(Locale.ROOT);
        };
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        open += (1f - open) * Math.min(1f, delta * 0.45f);
        float fit = Math.min(1.4f, Math.min((width - 10f) / W, (height - 10f) / H));
        unit = fit * (0.94f + 0.06f * open);
        originX = (width - W * unit) / 2f;
        originY = (height - H * unit) / 2f;
        int mx = (int) ((mouseX - originX) / unit);
        int my = (int) ((mouseY - originY) / unit);
        hits.clear();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(originX, originY);
        context.getMatrices().scale(unit, unit);
        round(context, -3, -3, W + 6, H + 6, 18, 0x40E00035);
        round(context, 0, 0, W, H, 16, WINDOW);
        drawRail(context, mx, my);
        drawTop(context);
        drawHero(context);
        drawCards(context, mx, my);
        drawSettings(context);
        drawSide(context, mx, my);
        drawProfiles(context);
        context.getMatrices().popMatrix();
    }

    private void drawRail(DrawContext context, int mx, int my) {
        round(context, 6, 6, 30, H - 12, 12, RAIL);
        text(context, "R1", 15, 14, WHITE);
        Module.Category[] all = Module.Category.values();
        for (int i = 0; i < all.length; i++) {
            Module.Category c = all[i];
            int y = 30 + i * 22;
            boolean active = c == category && search.isEmpty();
            boolean hover = inside(mx, my, 11, y, 20, 20);
            if (active || hover) round(context, 11, y, 20, 20, 10, active ? RED : CARD_HOVER);
            icon(context, ICONS[i], 14, y + 3, active ? WHITE : MUTED);
            if (hover) text(context, label(c), 44, 24, CREAM);
            hit(11, y, 20, 20, () -> {
                category = c;
                search = "";
                scrollRow = 0;
            }, null);
        }
        round(context, 11, 256, 20, 20, 8, CARD_HOVER);
        text(context, "+", 18, 262, WHITE);
        if (inside(mx, my, 11, 256, 20, 20)) text(context, "Edit HUD", 44, 24, CREAM);
        hit(11, 256, 20, 20, () -> client.setScreen(new HudEditorScreen(this)), null);
    }

    private void drawTop(DrawContext context) {
        int hour = LocalTime.now().getHour();
        String greeting = hour >= 5 && hour < 12 ? "Good morning, "
                : hour >= 12 && hour < 17 ? "Good afternoon, " : "Good evening, ";
        String name = client.getSession().getUsername();
        text(context, textRenderer.trimToWidth(greeting + name, 130), 44, 12, WHITE);
        round(context, 180, 7, 116, 17, 8, CARD);
        String shown = search.isEmpty() ? "Search" : textRenderer.trimToWidth(search, 85) + "_";
        text(context, shown, 190, 12, search.isEmpty() ? MUTED : WHITE);
        if (!search.isEmpty()) {
            text(context, "x", 285, 12, CREAM);
            hit(280, 7, 16, 17, () -> search = "", null);
        }
    }

    private void drawHero(DrawContext context) {
        round(context, 44, 34, 252, 74, 14, CORAL);
        // Original Rexcess1ve emblem in place of artwork.
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(246f, 42f);
        context.getMatrices().scale(8f, 8f);
        text(context, "R1", -3, 0, 0x60FFF3C4);
        context.getMatrices().popMatrix();

        Module m = selected;
        round(context, 54, 40, 58, 13, 6, CREAM);
        context.drawText(textRenderer, m == null ? "R1" : m.enabled ? "Enabled" : "Disabled", 61, 43, WINDOW, false);
        text(context, m == null ? "Rexcess1ve" : m.name, 54, 58, WHITE);
        wrap(context, m == null ? "ULTIMATE PVP CLIENT. Right-click a module card to see it here." : m.description,
                54, 71, 180, CREAM);
        if (m != null) {
            round(context, 54, 91, 64, 13, 6, WHITE);
            context.drawText(textRenderer, m.enabled ? "Turn off" : "Turn on", 62, 94, WINDOW, false);
            hit(54, 91, 64, 13, () -> toggle(m), null);
        }
    }

    private void drawCards(DrawContext context, int mx, int my) {
        List<Module> list = visible();
        text(context, search.isEmpty() ? label(category) : "Results", 44, 114, WHITE);
        int rows = Math.max(1, (list.size() + 2) / 3);
        scrollRow = Math.max(0, Math.min(scrollRow, rows - 2));
        if (!notice.isEmpty()) {
            text(context, textRenderer.trimToWidth(notice, 170), 126, 114, CREAM);
        } else if (rows > 2) {
            text(context, "Scroll for more", 214, 114, MUTED);
        }
        if (list.isEmpty()) {
            text(context, search.isEmpty() ? "No modules in this category yet" : "No results", 44, 140, MUTED);
            return;
        }
        for (int i = scrollRow * 3; i < Math.min(list.size(), scrollRow * 3 + 6); i++) {
            Module m = list.get(i);
            int x = 44 + (i % 3) * 86;
            int y = 126 + (i / 3 - scrollRow) * 56;
            boolean hover = inside(mx, my, x, y, 80, 52);
            if (m == selected) round(context, x - 1, y - 1, 82, 54, 11, CREAM);
            round(context, x, y, 80, 52, 10, hover ? CARD_HOVER : CARD);
            wrap(context, m.name, x + 7, y + 7, 68, WHITE);

            float knob = knobs.getOrDefault(m, m.enabled ? 1f : 0f);
            knob += ((m.enabled ? 1f : 0f) - knob) * 0.25f;
            knobs.put(m, knob);
            round(context, x + 7, y + 36, 20, 10, 5, m.enabled ? RED : 0xFF6B4447);
            round(context, x + 8 + Math.round(knob * 10), y + 37, 8, 8, 4, WHITE);
            if (m.key != GLFW.GLFW_KEY_UNKNOWN) {
                text(context, textRenderer.trimToWidth(keyName(m.key), 34), x + 33, y + 37, MUTED);
            }
            text(context, "...", x + 68, y + 37, MUTED);
            hit(x, y, 80, 52, () -> toggle(m), () -> selected = m);
            hit(x + 64, y + 32, 16, 18, () -> selected = m, null);
        }
    }

    private void drawSettings(DrawContext context) {
        round(context, 44, 242, 252, 42, 12, CARD);
        Module m = selected;
        if (m == null) {
            text(context, "Right-click a module for settings", 54, 259, MUTED);
            return;
        }
        String key = binding == m ? "Press a key" : m.key == GLFW.GLFW_KEY_UNKNOWN ? "Key: none" : "Key: " + keyName(m.key);
        pill(context, 50, 247, 74, textRenderer.trimToWidth(key, 68), () -> {
            binding = m;
            notice = "Esc clears the key";
        });
        if (m.renderer != null) {
            pill(context, 128, 247, 16, "-", () -> scale(m, -0.1f));
            text(context, String.format(Locale.ROOT, "%.1fx", m.scale), 148, 250, WHITE);
            pill(context, 174, 247, 16, "+", () -> scale(m, 0.1f));
            pill(context, 194, 247, 46, m.background ? "BG on" : "BG off", () -> m.background = !m.background);
            swatch(context, 50, "Text", m.color, () -> {
                m.color = next(COLORS, m.color);
                m.rainbow = false;
            });
            swatch(context, 108, "Back", m.bgColor, () -> {
                m.bgColor = next(BACKGROUNDS, m.bgColor);
                m.background = true;
            });
            pill(context, 166, 265, 74, m.rainbow ? "Rainbow on" : "Rainbow", () -> m.rainbow = !m.rainbow);
        }
        pill(context, 246, 265, 44, "Reset", m::reset);
    }

    private void swatch(DrawContext context, int x, String label, int color, Runnable action) {
        round(context, x, 265, 54, 13, 6, CARD_HOVER);
        text(context, label, x + 7, 268, WHITE);
        round(context, x + 38, 266, 11, 11, 5, color);
        hit(x, 265, 54, 13, action, null);
    }

    private void drawSide(DrawContext context, int mx, int my) {
        List<Module> active = Modules.ALL.stream().filter(m -> m.enabled).toList();
        for (int i = 0; i < 3; i++) {
            int y = 8 + i * 30;
            Module m = i < active.size() ? active.get(i) : null;
            round(context, 302, y, 116, 26, 10, m != null && inside(mx, my, 302, y, 116, 26) ? CARD_HOVER : CARD);
            round(context, 307, y + 4, 18, 18, 6, m == null ? WINDOW : RED);
            if (m == null) {
                text(context, "Empty", 330, y + 9, MUTED);
                continue;
            }
            icon(context, ICONS[m.category.ordinal()], 309, y + 6, WHITE);
            text(context, textRenderer.trimToWidth(m.name, 74), 330, y + 9, WHITE);
            text(context, ">", 408, y + 9, MUTED);
            hit(302, y, 116, 26, () -> selected = m, null);
        }

        text(context, "Your statistics", 302, 114, WHITE);
        round(context, 302, 126, 116, 158, 14, CARD);
        round(context, 320, 134, 80, 80, 40, VIOLET);
        round(context, 322, 132, 80, 80, 40, CREAM);
        round(context, 318, 131, 80, 80, 40, CORAL);
        round(context, 325, 137, 68, 68, 34, CARD);
        centered(context, "Modules on", 359, 158, MUTED);
        centered(context, active.size() + " / " + Modules.ALL.size(), 359, 173, WHITE);

        bubble(context, 306, "FPS", Integer.toString(client.getCurrentFps()), RED);
        bubble(context, 345, "Totem", count(Items.TOTEM_OF_UNDYING), 0xFF9A7B2F);
        bubble(context, 384, "Ping", ping(), VIOLET);
    }

    private void drawProfiles(DrawContext context) {
        round(context, 424, 6, 30, H - 12, 12, RAIL);
        String[] profiles = {"default", "crystal", "practice"};
        for (int i = 0; i < profiles.length; i++) {
            int y = 14 + i * 28;
            boolean active = profiles[i].equals(Config.profile());
            if (active) round(context, 427, y - 2, 24, 24, 12, CREAM);
            round(context, 429, y, 20, 20, 10, active ? RED : CARD_HOVER);
            centered(context, profiles[i].substring(0, 1).toUpperCase(Locale.ROOT), 439, y + 6, WHITE);
            int index = i;
            hit(429, y, 20, 20, () -> {
                Config.select(index);
                binding = null;
            }, null);
        }
    }

    private void bubble(DrawContext context, int x, String name, String value, int color) {
        round(context, x + 4, 222, 24, 24, 12, color);
        centered(context, name.substring(0, 1), x + 16, 230, WHITE);
        centered(context, value, x + 16, 252, WHITE);
        centered(context, name, x + 16, 266, MUTED);
    }

    private String count(Item item) {
        if (client.player == null) return "-";
        int total = 0;
        for (int i = 0; i < client.player.getInventory().size(); i++) {
            if (client.player.getInventory().getStack(i).isOf(item)) {
                total += client.player.getInventory().getStack(i).getCount();
            }
        }
        return Integer.toString(total);
    }

    private String ping() {
        if (client.player == null || client.getNetworkHandler() == null) return "-";
        PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        return entry == null ? "-" : Integer.toString(entry.getLatency());
    }

    private static void toggle(Module m) {
        m.toggle();
    }

    private static void scale(Module m, float change) {
        m.scale = Math.max(0.5f, Math.min(3.0f, m.scale + change));
    }

    private static int next(int[] options, int current) {
        for (int i = 0; i < options.length; i++) {
            if (options[i] == current) return options[(i + 1) % options.length];
        }
        return options[0];
    }

    private static String keyName(int key) {
        return InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
    }

    private void hit(int x, int y, int w, int h, Runnable left, Runnable right) {
        hits.add(new Hit(x, y, w, h, left, right));
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void pill(DrawContext context, int x, int y, int w, String label, Runnable action) {
        round(context, x, y, w, 13, 6, CARD_HOVER);
        centered(context, label, x + w / 2, y + 3, WHITE);
        hit(x, y, w, 13, action, null);
    }

    private void text(DrawContext context, String value, int x, int y, int color) {
        context.drawText(textRenderer, value, x, y, color, false);
    }

    private void centered(DrawContext context, String value, int centerX, int y, int color) {
        text(context, value, centerX - textRenderer.getWidth(value) / 2, y, color);
    }

    /** Word wrap, at most two lines. */
    private void wrap(DrawContext context, String value, int x, int y, int maxWidth, int color) {
        String line = "";
        int row = 0;
        for (String word : value.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (textRenderer.getWidth(next) > maxWidth && !line.isEmpty() && row == 0) {
                text(context, line, x, y, color);
                row = 1;
                line = word;
            } else {
                line = next;
            }
        }
        text(context, textRenderer.trimToWidth(line, maxWidth), x, y + row * 10, color);
    }

    private static void icon(DrawContext context, int[] rows, int x, int y, int color) {
        for (int row = 0; row < 7; row++) {
            for (int col = 0; col < 7; col++) {
                if ((rows[row] & (0x40 >> col)) != 0) {
                    context.fill(x + col * 2, y + row * 2, x + col * 2 + 2, y + row * 2 + 2, color);
                }
            }
        }
    }

    /** Rounded rectangle built from one-pixel rows in the corners. */
    private static void round(DrawContext context, int x, int y, int w, int h, int radius, int color) {
        int r = Math.min(radius, Math.min(w, h) / 2);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            context.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            context.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        context.fill(x, y + r, x + w, y + h - r, color);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = (click.x() - originX) / unit;
        double my = (click.y() - originY) / unit;
        boolean right = click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        // Later entries are drawn on top, so search from the end.
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!inside(mx, my, hit.x(), hit.y(), hit.w(), hit.h())) continue;
            Runnable action = right && hit.right() != null ? hit.right() : hit.left();
            notice = "";
            action.run();
            Config.save();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scrollRow -= (int) Math.signum(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (binding != null) {
            if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
                notice = "Right Shift is reserved for this menu";
                return true;
            }
            binding.key = key == GLFW.GLFW_KEY_ESCAPE ? GLFW.GLFW_KEY_UNKNOWN : key;
            notice = conflict(binding);
            binding = null;
            Config.save();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            scrollRow = 0;
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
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

    @Override
    public boolean charTyped(CharInput input) {
        if (binding == null && search.length() < 24) {
            search += input.asString();
            scrollRow = 0;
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
