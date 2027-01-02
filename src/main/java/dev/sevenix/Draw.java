package dev.sevenix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Smooth shapes, icons and text backed by high resolution textures and a TTF font. */
public final class Draw {
    /** Names shown in the menu; the last one is Minecraft's own font. */
    public static final String[] FAMILIES = {"Poppins", "Anton", "Comic", "Serif", "Mono", "Minecraft"};
    private static final String[] PREFIXES = {"ui", "anton", "comic", "serif", "mono"};
    private static final Style[][] FONTS = new Style[PREFIXES.length][65];
    private static final Identifier[] CIRCLES = new Identifier[65];
    private static int size = 8;
    private static int family;

    static {
        for (int f = 0; f < PREFIXES.length; f++) {
            for (int q = 4; q <= 64; q += q < 32 ? 1 : 8) {
                FONTS[f][q] = Style.EMPTY.withFont(
                        new StyleSpriteSource.Font(Identifier.of("sevenix", PREFIXES[f] + "_" + q)));
            }
        }
        for (int n = 1; n < CIRCLES.length; n++) {
            CIRCLES[n] = Identifier.of("sevenix", "textures/gui/circle/r" + n + ".png");
        }
    }

    private Draw() {}

    /**
     * Picks the font rasterised for this many screen pixels per unit and returns the
     * exact ratio to draw at. Minecraft does not smooth font textures, so the two must match.
     */
    public static float fontScale(float pixelsPerUnit) {
        int q = Math.max(4, Math.min(64, (int) (pixelsPerUnit * 4f + 0.01f)));
        if (q > 32) q -= q % 8;
        size = q;
        return q / 4f;
    }

    /** Chooses the typeface for the text drawn and measured from now on. */
    public static void family(int index) {
        family = Math.max(0, Math.min(FAMILIES.length - 1, index));
    }

    /** Screen pixels covered by this many units under the current transform. */
    private static int screenPixels(DrawContext c, int units) {
        return Math.round(units * c.getMatrices().m00()
                * MinecraftClient.getInstance().getWindow().getScaleFactor());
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

    private static void corner(DrawContext c, int x, int y, int units, int u, int v, int color) {
        // The texture is made for this many screen pixels, so its smooth edge is drawn one to one.
        int n = Math.max(1, Math.min(64, screenPixels(c, units)));
        c.drawTexture(RenderPipelines.GUI_TEXTURED, CIRCLES[n], x, y, u == 0 ? 0 : n, v == 0 ? 0 : n,
                units, units, n, n, n * 2, n * 2, color);
    }

    public static void icon(DrawContext c, String name, int x, int y, int units, int color) {
        int z = Math.max(12, Math.min(96, (screenPixels(c, units) + 3) / 4 * 4));
        Identifier id = Identifier.of("sevenix", "textures/gui/icon/" + name + "_" + z + ".png");
        c.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, units, units, z, z, z, z, color);
    }

    /** Wraps a styled text, such as a server's, so that it uses the chosen typeface but keeps its colours. */
    public static Text inFont(Text value) {
        return Text.empty()
                .setStyle(family < PREFIXES.length ? FONTS[family][size] : Style.EMPTY)
                .append(value);
    }

    private static Text styled(String value) {
        return Text.literal(value)
                .setStyle(family < PREFIXES.length ? FONTS[family][size] : Style.EMPTY);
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
