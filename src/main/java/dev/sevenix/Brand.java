package dev.sevenix;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** Logo textures and drifting embers shared by the title and loading screens. All sizes are screen pixels. */
public final class Brand {
    public static final int BG = 0x0E0B0C;
    public static final int RED = 0xD61F3A;
    public static final int PANEL = 0x7A0C1E;
    public static final int WHITE = 0xF0EBEA;
    public static final int GREY = 0x80746F;

    private Brand() {}

    private static Identifier id(String name) {
        return Identifier.of("sevenix", "textures/gui/" + name + ".png");
    }

    private static void texture(DrawContext c, String name, int x, int y, int w, int h, int texW, int texH, int color) {
        c.drawTexture(RenderPipelines.GUI_TEXTURED, id(name), x, y, 0, 0, w, h, texW, texH, texW, texH, color);
    }

    /** A 16:9 background scaled to cover the whole window. */
    public static void background(DrawContext c, String name, int w, int h, int color) {
        float scale = Math.max(w / 1280f, h / 720f);
        int bw = (int) Math.ceil(1280 * scale);
        int bh = (int) Math.ceil(720 * scale);
        texture(c, name, (w - bw) / 2, h - bh, bw, bh, 1280, 720, color);
    }

    /** The supplied bar, stretched into a title screen button. */
    public static void bar(DrawContext c, int x, int y, int w, int h) {
        texture(c, "title_button", x, y, w, h, 200, 18, 0xFFFFFFFF);
    }

    /** "CL13NT", centred on x. */
    public static void clientWord(DrawContext c, int cx, int y, int h, int color) {
        int w = Math.round(h * 368 / 100f);
        texture(c, "client_word", cx - w / 2, y, w, h, 368, 100, color);
    }

    /** The crown mark, centred on the given point. */
    public static void mark(DrawContext c, int cx, int cy, int h, int color) {
        int w = Math.round(h * MARK_W / (float) MARK_H);
        texture(c, "mark", cx - w / 2, cy - h / 2, w, h, MARK_W, MARK_H, color);
    }

    public static int wordmarkWidth(int h) {
        return Math.round(h * WORD_W / (float) 100);
    }

    public static void wordmark(DrawContext c, int x, int y, int h, int color) {
        texture(c, "wordmark", x, y, wordmarkWidth(h), h, WORD_W, 100, color);
    }

    /** A whole percentage, centred on x. */
    public static void percent(DrawContext c, int percent, int cx, int y, int h, int color) {
        String value = percent + "%";
        int cell = Math.round(h * 40 / 64f);
        int x = cx - value.length() * cell / 2;
        for (int i = 0; i < value.length(); i++) {
            int index = value.charAt(i) == '%' ? 10 : value.charAt(i) - '0';
            c.drawTexture(RenderPipelines.GUI_TEXTURED, id("digits"), x + i * cell, y, index * cell, 0, cell, h,
                    cell, h, cell * 11, h, color);
        }
    }

    /** Small sparks rising inside a rectangle. Positions come from the clock, so nothing is stored. */
    public static void embers(DrawContext c, int left, int top, int width, int height, int count, int alpha) {
        if (width <= 0 || height <= 0) return;
        double time = System.currentTimeMillis() % 1_000_000 / 1000.0;
        for (int i = 0; i < count; i++) {
            double seed = i * 0.6180339887;
            double life = (seed * 7 + time * (0.035 + 0.03 * (seed % 1))) % 1;
            int x = left + (int) (((seed * 3.7) % 1) * width + Math.sin(time * 0.7 + i) * width * 0.015);
            int y = top + (int) ((1 - life) * height);
            int size = 2 + i % 4;
            int a = (int) (alpha * Math.sin(life * Math.PI));
            if (a > 4) Draw.round(c, x, y, size, size, size / 2, a << 24 | 0xFF5A5A);
        }
    }

    private static final int MARK_W = 526;
    private static final int MARK_H = 360;
    private static final int WORD_W = 630;
}
