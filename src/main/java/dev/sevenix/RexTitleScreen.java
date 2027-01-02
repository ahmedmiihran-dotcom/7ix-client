package dev.sevenix;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;

/** Centred main menu over the rotating panorama. */
public final class RexTitleScreen extends Screen {
    private static final String[] LABELS = {"SINGLEPLAYER", "MULTIPLAYER", "MODS", "REALMS", "OPTIONS", "QUIT"};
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

    /** Button rectangles {left, top, width, height} in GUI units, the size of Minecraft's own buttons. */
    private static final int[][] BUTTONS = {
        {-100, 0, 200, 20}, {-100, 24, 200, 20}, {-100, 48, 200, 20}, {-100, 72, 200, 20},
        {-100, 96, 98, 20}, {2, 96, 98, 20}};

    /** Screen position of a layout x, keeping the layout centred on wide windows. */
    private int cx(double units) {
        return Math.round(client.getWindow().getScaleFactor() * width / 2f) + px(units - 640);
    }

    /** Screen position of a layout y, keeping the layout centred on tall windows. */
    private int cy(double units) {
        return Math.round(client.getWindow().getScaleFactor() * height / 2f) + px(units - 360);
    }

    private int[] bounds(int i) {
        float pixels = client.getWindow().getScaleFactor();
        int[] r = BUTTONS[i];
        return new int[] {Math.round(pixels * width / 2f) + Math.round(r[0] * pixels),
            cy(304) + Math.round(r[1] * pixels), Math.round(r[2] * pixels), Math.round(r[3] * pixels)};
    }

    private int buttonAt(double guiX, double guiY) {
        float pixels = client.getWindow().getScaleFactor();
        double x = guiX * pixels;
        double y = guiY * pixels;
        for (int i = 0; i < BUTTONS.length; i++) {
            int[] r = bounds(i);
            if (x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]) return i;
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

    /** The player's own name in their font and colour, where the wordmark normally is. */
    private void customName(DrawContext c, Module name, int w) {
        Draw.family(name.font);
        float ratio = Draw.fontScale(px(72) / 8f);
        int textWidth = Math.round(Draw.width(textRenderer, name.label) * ratio);
        label(c, name.label, (w - textWidth) / 2, cy(176) - Math.round(4 * ratio), px(72), name.color);
        Draw.family(0);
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

        // The rotating panorama, dimmed a little so the buttons stay readable.
        renderPanoramaBackground(c, delta);
        c.fill(0, 0, width, height, 0x40000000);

        c.getMatrices().pushMatrix();
        c.getMatrices().scale(1f / pixels, 1f / pixels);
        int word = px(54);
        Module name = Modules.get("watermark");
        if (name.enabled && !name.label.isBlank()) {
            customName(c, name, w);
        } else {
            Brand.wordmark(c, (w - Brand.wordmarkWidth(word)) / 2, cy(148), word, 0xFFB9B9BE);
        }
        Brand.clientWord(c, w / 2, cy(212), px(40), 0xFF86868C);

        int hovered = buttonAt(mouseX, mouseY);
        for (int i = 0; i < BUTTONS.length; i++) {
            hover[i] += ((hovered == i ? 1f : 0f) - hover[i]) * step;
            int[] r = bounds(i);
            int left = r[0];
            int top = r[1];
            int bw = r[2];
            int bh = r[3];
            Brand.bar(c, left, top, bw, bh);
            if (hover[i] > 0.02f) c.fill(left, top, left + bw, top + bh, (int) (48 * hover[i]) << 24 | 0xFFFFFF);
            float size = 9 * pixels;
            float ratio = Draw.fontScale(size / 8f);
            int textWidth = Math.round(Draw.width(textRenderer, LABELS[i]) * ratio);
            label(c, LABELS[i], left + (bw - textWidth) / 2, top + Math.round((bh - 8 * ratio) / 2f), (int) size,
                    0xFF000000 | Brand.WHITE);
        }

        label(c, "Rexcess1ve 2.0.0 beta  |  Minecraft 1.21.11", px(20), h - px(28), px(13), 0xFFBEAAAE);
        String copyright = "Copyright Mojang AB. Do not distribute!";
        int copyrightWidth = Math.round(Draw.width(textRenderer, copyright) * Draw.fontScale(px(13) / 8f));
        label(c, copyright, w - copyrightWidth - px(20), h - px(28), px(13), 0xFFBEAAAE);

        // Fade in from black when the menu opens.
        int fade = (int) (255 * Math.max(0f, 1f - (now - openedAt) / 300f));
        if (fade > 0) c.fill(0, 0, w, h, fade << 24);
        c.getMatrices().popMatrix();
    }

    /** Opens Mod Menu's list of installed mods, falling back to our own menu if it cannot be loaded. */
    private void openModList() {
        try {
            Object screen = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi")
                    .getMethod("createModsScreen", Screen.class)
                    .invoke(null, this);
            client.setScreen((Screen) screen);
        } catch (ReflectiveOperationException | LinkageError e) {
            client.setScreen(new ClickGuiScreen(this));
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        switch (buttonAt(click.x(), click.y())) {
            case 0 -> client.setScreen(new SelectWorldScreen(this));
            case 1 -> client.setScreen(new MultiplayerScreen(this));
            case 2 -> openModList();
            case 3 -> client.setScreen(new RealmsMainScreen(this));
            case 4 -> client.setScreen(new OptionsScreen(this, client.options));
            case 5 -> client.scheduleStop();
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
