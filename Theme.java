package dev.sevenix;

import net.minecraft.client.gui.DrawContext;

/** Blood Fantasy palette (ARGB). */
public final class Theme {
    public static final int BACKGROUND = 0xF0090909;
    public static final int PANEL = 0xFF151010;
    public static final int HUD_BACKGROUND = 0xB0090909;
    public static final int CRIMSON = 0xFFB00020;
    public static final int BLOOD = 0xFFE00035;
    public static final int DARK_RED = 0xFF57000D;
    public static final int TEXT = 0xFFF5F0F0;
    public static final int SECONDARY_TEXT = 0xFF999090;
    public static final int DISABLED = 0xFF333030;
    public static final int GLOW = 0x40E00035;

    private Theme() {}

    public static void roundedRect(DrawContext context, int x, int y, int width, int height, int color) {
        context.fill(x + 2, y, x + width - 2, y + 1, color);
        context.fill(x + 1, y + 1, x + width - 1, y + 2, color);
        context.fill(x, y + 2, x + width, y + height - 2, color);
        context.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, color);
        context.fill(x + 2, y + height - 1, x + width - 2, y + height, color);
    }
}
