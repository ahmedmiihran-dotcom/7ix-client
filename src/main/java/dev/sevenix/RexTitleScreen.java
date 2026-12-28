package dev.sevenix;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;

/** Flat two-tone main menu: text buttons on the left, the crown mark on a red panel. */
public final class RexTitleScreen extends Screen {
    private static final String[] LABELS = {"Singleplayer", "Multiplayer", "Realms", "Options", "Quit game"};
    private final float[] hover = new float[LABELS.length];
    private final long openedAt = System.currentTimeMillis();
    private long lastFrame = openedAt;
    /** Screen pixels per design unit, on a 1280 x 720 layout. */
    private float k = 1f;

    public RexTitleScreen() {
        super(Text.literal("Rexcess1ve"));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    private int px(double units) {
        return (int) Math.round(units * k);
    }

    private int buttonAt(double guiX, double guiY) {
        float pixels = client.getWindow().getScaleFactor();
        double x = guiX * pixels;
        double y = guiY * pixels;
        for (int i = 0; i < LABELS.length; i++) {
            if (x >= px(70) && x < px(420) && y >= px(300 + i * 58) && y < px(358 + i * 58)) return i;
        }
        return -1;
    }

    private void label(DrawContext c, String text, int x, int y, int size, int color) {
        float ratio = Draw.fontScale(size / 8f);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(ratio, ratio);
        Draw.text(c, textRenderer, text, 0, 0, color);
        c.getMatrices().popMatrix();
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        float pixels = client.getWindow().getScaleFactor();
        int w = Math.round(width * pixels);
        int h = Math.round(height * pixels);
        k = Math.min(w / 1280f, h / 720f);
        long now = System.currentTimeMillis();
        float step = Math.min(1f, (now - lastFrame) / 120f);
        lastFrame = now;

        c.getMatrices().pushMatrix();
        c.getMatrices().scale(1f / pixels, 1f / pixels);
        c.fill(0, 0, w, h, 0xFF000000 | Brand.BG);
        int split = Math.round(w * 0.59f);
        c.fill(split, 0, w, h, 0xFF000000 | Brand.PANEL);
        Brand.embers(c, split, 0, w - split, h, 40, 150);
        Brand.mark(c, (split + w) / 2, h / 2, px(260), 0xFF000000 | Brand.BG);

        Brand.mark(c, px(112), px(112), px(56), 0xFF000000 | Brand.RED);
        Brand.wordmark(c, px(78), px(152), px(64), 0xFF000000 | Brand.WHITE);
        label(c, "PVP CLIENT  1.21.11", px(82), px(222), px(16), 0xFF000000 | Brand.GREY);

        int hovered = buttonAt(mouseX, mouseY);
        for (int i = 0; i < LABELS.length; i++) {
            hover[i] += ((hovered == i ? 1f : 0f) - hover[i]) * step;
            int y = px(312 + i * 58);
            if (hover[i] > 0.02f) {
                int bar = px(26 * hover[i]);
                c.fill(px(80), y + (px(28) - bar) / 2, px(84), y + (px(28) + bar) / 2, 0xFF000000 | Brand.RED);
            }
            int grey = (int) (170 + 70 * hover[i]);
            label(c, LABELS[i], px(80 + 22 * hover[i]), y, px(30), 0xFF000000 | grey << 16 | (grey - 8) << 8 | (grey - 8));
        }
        label(c, "Copyright Mojang AB. Do not distribute!", px(80), h - px(40), px(13), 0xFF000000 | Brand.GREY);

        // Fade in from black when the menu opens.
        int fade = (int) (255 * Math.max(0f, 1f - (now - openedAt) / 300f));
        if (fade > 0) c.fill(0, 0, w, h, fade << 24);
        c.getMatrices().popMatrix();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        switch (buttonAt(click.x(), click.y())) {
            case 0 -> client.setScreen(new SelectWorldScreen(this));
            case 1 -> client.setScreen(new MultiplayerScreen(this));
            case 2 -> client.setScreen(new RealmsMainScreen(this));
            case 3 -> client.setScreen(new OptionsScreen(this, client.options));
            case 4 -> client.scheduleStop();
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
