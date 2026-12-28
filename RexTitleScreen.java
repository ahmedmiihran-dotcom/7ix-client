package dev.sevenix;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Main menu drawn over the Rexcess1ve artwork. Buttons sit exactly on the painted ones. */
public final class RexTitleScreen extends Screen {
    private static final Identifier ART = Identifier.of("sevenix", "textures/gui/title.png");
    private static final int ART_W = 1672;
    private static final int ART_H = 941;
    /** Left, top, right, bottom in artwork pixels. */
    private static final int[][] BUTTONS = {
        {566, 430, 1105, 496}, {567, 507, 1103, 571}, {567, 581, 1104, 645},
        {526, 673, 820, 739}, {851, 673, 1148, 739}};
    private float scale = 1f;
    private float originX;
    private float originY;

    public RexTitleScreen() {
        super(Text.literal("Rexcess1ve"));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Cover the whole window, trimming whatever does not fit.
        scale = Math.max((float) width / ART_W, (float) height / ART_H);
        originX = (width - ART_W * scale) / 2f;
        originY = (height - ART_H * scale) / 2f;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, ART, Math.round(originX), Math.round(originY), 0, 0,
                Math.round(ART_W * scale), Math.round(ART_H * scale), ART_W, ART_H, ART_W, ART_H);

        Draw.fontScale(client.getWindow().getScaleFactor());
        for (int i = 0; i < BUTTONS.length; i++) {
            int[] b = BUTTONS[i];
            int x = Math.round(originX + b[0] * scale);
            int y = Math.round(originY + b[1] * scale);
            int w = Math.round((b[2] - b[0]) * scale);
            int h = Math.round((b[3] - b[1]) * scale);
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
            // The artwork already shows the button; only light it up under the mouse.
            if (!hover) continue;
            context.fill(x, y, x + w, y + h, 0x30FF2E55);
            context.fill(x, y, x + w, y + 1, 0xFFFF2E55);
            context.fill(x, y + h - 1, x + w, y + h, 0xFFFF2E55);
            context.fill(x, y, x + 1, y + h, 0xFFFF2E55);
            context.fill(x + w - 1, y, x + w, y + h, 0xFFFF2E55);
        }
        String legal = "Copyright Mojang AB. Do not distribute!";
        // Centred, clear of the version label and slogan painted in the corners.
        Draw.text(context, textRenderer, legal, (width - Draw.width(textRenderer, legal)) / 2, height - 11,
                0xC0FFFFFF);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = (click.x() - originX) / scale;
        double y = (click.y() - originY) / scale;
        for (int i = 0; i < BUTTONS.length; i++) {
            int[] b = BUTTONS[i];
            if (x < b[0] || x >= b[2] || y < b[1] || y >= b[3]) continue;
            switch (i) {
                case 0 -> client.setScreen(new SelectWorldScreen(this));
                case 1 -> client.setScreen(new MultiplayerScreen(this));
                case 2 -> client.setScreen(new RealmsMainScreen(this));
                case 3 -> client.setScreen(new OptionsScreen(this, client.options));
                default -> client.scheduleStop();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
