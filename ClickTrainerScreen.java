package dev.sevenix;

import java.util.Locale;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Five second clicking test. It only counts your own clicks inside this screen. */
public final class ClickTrainerScreen extends Screen {
    private static final long LENGTH_MS = 5000;
    private final Screen parent;
    private long startedAt;
    private int clicks;
    private float last;

    public ClickTrainerScreen(Screen parent) {
        super(Text.literal("Click Trainer"));
        this.parent = parent;
    }

    private void finishIfOver() {
        if (startedAt == 0 || System.currentTimeMillis() - startedAt < LENGTH_MS) return;
        last = clicks / (LENGTH_MS / 1000f);
        startedAt = 0;
        GuiSettings gui = GuiSettings.get();
        if (last > gui.bestCps) {
            gui.bestCps = last;
            gui.save();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        finishIfOver();
        Draw.fontScale(client.getWindow().getScaleFactor());
        int cx = width / 2;
        int cy = height / 2;
        Draw.round(context, cx - 110, cy - 60, 220, 120, 14, 0xF022141A);
        center(context, "Click Trainer", cy - 48, 0xFFFFFFFF);
        if (startedAt == 0) {
            center(context, "Click to start a 5 second test", cy - 24, 0xFFB59AA2);
        } else {
            float left = (LENGTH_MS - (System.currentTimeMillis() - startedAt)) / 1000f;
            center(context, String.format(Locale.ROOT, "%d clicks, %.1f s left", clicks, left), cy - 24, 0xFFFFFFFF);
        }
        center(context, String.format(Locale.ROOT, "Last: %.1f CPS", last), cy, GuiSettings.get().accent);
        center(context, String.format(Locale.ROOT, "Best: %.1f CPS", GuiSettings.get().bestCps), cy + 16, 0xFFFFFFFF);
        center(context, "Esc to go back", cy + 40, 0xFFB59AA2);
    }

    private void center(DrawContext context, String value, int y, int color) {
        Draw.text(context, textRenderer, value, (width - Draw.width(textRenderer, value)) / 2, y, color);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return false;
        finishIfOver();
        if (startedAt == 0) {
            startedAt = System.currentTimeMillis();
            clicks = 0;
        }
        clicks++;
        return true;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
