package dev.sevenix;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Smooth shapes, icons and text backed by high resolution textures and a TTF font. */
public final class Draw {
    private static final Identifier CIRCLE = Identifier.of("sevenix", "textures/gui/circle.png");
    private static final Style[] FONTS = new Style[33];
    private static Style font;

    static {
        for (int q = 4; q < FONTS.length; q++) {
            FONTS[q] = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("sevenix", "ui_" + q)));
        }
        font = FONTS[8];
    }

    private Draw() {}

    /**
     * Picks the font rasterised for this many screen pixels per unit and returns the
     * exact ratio to draw at. Minecraft does not smooth font textures, so the two must match.
     */
    public static float fontScale(float pixelsPerUnit) {
        int q = Math.max(4, Math.min(FONTS.length - 1, (int) (pixelsPerUnit * 4f + 0.01f)));
        font = FONTS[q];
        return q / 4f;
    }

    public static void round(DrawContext c, int x, int y, int w, int h, int radius, int color) {
        int r = Math.min(radius, Math.min(w, h) / 2);
        if (r > 0) {
            corner(c, x, y, r, 0, 0, color);
            corner(c, x + w - r, y, r, 128, 0, color);
            corner(c, x, y + h - r, r, 0, 128, color);
            corner(c, x + w - r, y + h - r, r, 128, 128, color);
        }
        c.fill(x + r, y, x + w - r, y + r, color);
        c.fill(x, y + r, x + w, y + h - r, color);
        c.fill(x + r, y + h - r, x + w - r, y + h, color);
    }

    private static void corner(DrawContext c, int x, int y, int size, int u, int v, int color) {
        c.drawTexture(RenderPipelines.GUI_TEXTURED, CIRCLE, x, y, u, v, size, size, 128, 128, 256, 256, color);
    }

    public static void icon(DrawContext c, String name, int x, int y, int size, int color) {
        Identifier id = Identifier.of("sevenix", "textures/gui/" + name + ".png");
        c.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, size, size, 96, 96, 96, 96, color);
    }

    private static Text styled(String value) {
        return Text.literal(value).setStyle(font);
    }

    public static int width(TextRenderer font, String value) {
        return font.getWidth(styled(value));
    }

    public static void text(DrawContext c, TextRenderer font, String value, int x, int y, int color) {
        text(c, font, value, x, y, color, false);
    }

    public static void text(DrawContext c, TextRenderer font, String value, int x, int y, int color,
            boolean shadow) {
        c.drawText(font, styled(value), x, y, color, shadow);
    }

    /** Cuts the text so that it fits in the given width. */
    public static String trim(TextRenderer font, String value, int max) {
        while (!value.isEmpty() && width(font, value) > max) value = value.substring(0, value.length() - 1);
        return value;
    }
}
