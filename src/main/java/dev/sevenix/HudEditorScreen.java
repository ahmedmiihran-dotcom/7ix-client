package dev.sevenix;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Drag enabled HUD elements to move them; scroll over one to resize it. */
public final class HudEditorScreen extends Screen {
    private final Screen parent;
    private Module dragging;
    private double offsetX;
    private double offsetY;

    public HudEditorScreen(Screen parent) {
        super(Text.literal("Rexcess1ve HUD Editor"));
        this.parent = parent;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Draw.fontScale(client.getWindow().getScaleFactor());
        String help = "Drag to move, scroll to resize, Esc to save";
        Draw.text(context, textRenderer, help, (width - Draw.width(textRenderer, help)) / 2, height / 2, Theme.TEXT);
        if (client.player == null) return;
        for (Module module : Modules.ALL) {
            if (!module.enabled || module.renderer == null) continue;
            int w = Math.round(module.width * module.scale);
            int h = Math.round(module.height * module.scale);
            context.fill(module.x - 1, module.y - 1, module.x + w + 1, module.y + h + 1, Theme.GLOW);
            Modules.draw(context, client, module);
        }
    }

    private Module at(double x, double y) {
        for (Module m : Modules.ALL.reversed()) {
            if (m.enabled && m.renderer != null
                    && x >= m.x && x <= m.x + m.width * m.scale
                    && y >= m.y && y <= m.y + m.height * m.scale) {
                return m;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        dragging = at(click.x(), click.y());
        if (dragging == null) return false;
        offsetX = click.x() - dragging.x;
        offsetY = click.y() - dragging.y;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (dragging == null) return false;
        dragging.x = (int) Math.max(0, Math.min(width - 10, click.x() - offsetX));
        dragging.y = (int) Math.max(0, Math.min(height - 10, click.y() - offsetY));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging != null) Config.save();
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        Module module = at(mouseX, mouseY);
        if (module == null) return false;
        module.scale = (float) Math.max(0.5, Math.min(3.0, module.scale + vertical * 0.1));
        Config.save();
        return true;
    }

    @Override
    public void close() {
        Config.save();
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
