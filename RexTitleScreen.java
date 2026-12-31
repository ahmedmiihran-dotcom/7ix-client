package dev.sevenix;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;

/** Centred main menu over blocky red hills with drifting embers. */
public final class RexTitleScreen extends Screen {
    private static final String[] LABELS = {"SINGLEPLAYER", "MULTIPLAYER", "REALMS", "CLIENT FEATURES", "ACCOUNTS", "OPTIONS", "QUIT"};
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

    /** Button rectangles {left, top, right, bottom} on the 1280 x 720 layout, centred on x = 640. */
    private static final int[][] BUTTONS = {
        {480, 304, 800, 340}, {480, 348, 800, 384}, {480, 392, 800, 428}, {480, 436, 800, 472}, 
        {480, 480, 582, 512}, {589, 480, 691, 512}, {698, 480, 800, 512}};

    /** Screen position of a layout x, keeping the layout centred on wide windows. */
    private int cx(double units) {
        return Math.round(client.getWindow().getScaleFactor() * width / 2f) + px(units - 640);
    }

    /** Screen position of a layout y, keeping the layout centred on tall windows. */
    private int cy(double units) {
        return Math.round(client.getWindow().getScaleFactor() * height / 2f) + px(units - 360);
    }

    private int buttonAt(double guiX, double guiY) {
        float pixels = client.getWindow().getScaleFactor();
        double x = guiX * pixels;
        double y = guiY * pixels;
        for (int i = 0; i < BUTTONS.length; i++) {
            int[] r = BUTTONS[i];
            if (x >= cx(r[0]) && x < cx(r[2]) && y >= cy(r[1]) && y < cy(r[3])) return i;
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
        Brand.background(c, "title_bg", w, h, 0xFFFFFFFF);
        Brand.embers(c, 0, h / 4, w, h * 3 / 4, 60, 190);
        Brand.mark(c, w / 2, cy(135), px(110), 0xFF000000 | Brand.RED);
        int word = px(54);
        Brand.wordmark(c, (w - Brand.wordmarkWidth(word)) / 2, cy(201), word, 0xFF000000 | Brand.WHITE);

        int hovered = buttonAt(mouseX, mouseY);
        Module custom = Modules.get("custombuttons");
        int accent = custom.enabled ? CustomButtons.rgb(custom) : 0xC41A34;
        for (int i = 0; i < BUTTONS.length; i++) {
            hover[i] += ((hovered == i ? 1f : 0f) - hover[i]) * step;
            int[] r = BUTTONS[i];
            int left = cx(r[0]);
            int top = cy(r[1]);
            int bw = cx(r[2]) - left;
            int bh = cy(r[3]) - top;
            int radius = px(8);
            Draw.round(c, left, top, bw, bh, radius, 0x28FFFFFF);
            Draw.round(c, left + 1, top + 1, bw - 2, bh - 2, radius, 0xC00C080A);
            if (hover[i] > 0.02f) {
                Draw.round(c, left + 1, top + 1, bw - 2, bh - 2, radius, (int) (235 * hover[i]) << 24 | accent);
            }
            if (custom.enabled) {
                Draw.round(c, left + 1, top + 1, bw - 2, bh - 2, radius, Math.round(custom.value * 2.55f) << 24 | accent);
            }
            float size = px(i < 4 ? 16 : 14);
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

    /** Opens the bundled In-Game Account Switcher, which handles sign-in itself. */
    private void openAccounts() {
        try {
            Class<?> type = Class.forName("ru.vidtu.ias.screen.AccountScreen");
            for (var constructor : type.getConstructors()) {
                if (constructor.getParameterCount() == 1
                        && constructor.getParameterTypes()[0].isAssignableFrom(Screen.class)) {
                    client.setScreen((Screen) constructor.newInstance(this));
                    return;
                }
            }
            System.err.println("[Rexcess1ve] Account Switcher screen has an unexpected constructor");
        } catch (ReflectiveOperationException e) {
            System.err.println("[Rexcess1ve] Could not open Account Switcher: " + e);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        switch (buttonAt(click.x(), click.y())) {
            case 0 -> client.setScreen(new SelectWorldScreen(this));
            case 1 -> client.setScreen(new MultiplayerScreen(this));
            case 2 -> client.setScreen(new RealmsMainScreen(this));
            case 3 -> client.setScreen(new ClickGuiScreen(this));
            case 4 -> openAccounts();
            case 5 -> client.setScreen(new OptionsScreen(this, client.options));
            case 6 -> client.scheduleStop();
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
