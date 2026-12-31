package dev.sevenix;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.widget.SliderWidget;

/** Tints every vanilla-style button and slider, on every screen, with a colour you pick. */
public final class CustomButtons {
    private CustomButtons() {}

    static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                ScreenEvents.afterRender(screen).register((current, context, mouseX, mouseY, delta) -> {
                    Module module = Modules.get("custombuttons");
                    if (!module.enabled) return;
                    for (Element child : current.children()) tint(context, child, module, mouseX, mouseY);
                }));
    }

    /** The chosen colour, cycling through the hues when Rainbow is on. */
    static int rgb(Module module) {
        if (!module.rainbow) return module.color & 0xFFFFFF;
        float hue = (System.currentTimeMillis() % 4000) / 4000f;
        return java.awt.Color.HSBtoRGB(hue, 0.8f, 1f) & 0xFFFFFF;
    }

    private static void tint(DrawContext context, Element element, Module module, int mouseX, int mouseY) {
        if ((element instanceof PressableWidget || element instanceof SliderWidget)
                && element instanceof ClickableWidget button) {
            if (!button.visible) return;
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();
            boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
            int strength = Math.round(module.value * 2.55f);
            if (over) strength = Math.min(230, strength + 40);
            if (!button.active) strength /= 3;
            int color = rgb(module);
            // A see-through wash keeps the label readable; the solid edge shows the colour clearly.
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, strength << 24 | color);
            int edge = (button.active ? 0xFF : 0x70) << 24 | color;
            context.fill(x, y, x + w, y + 1, edge);
            context.fill(x, y + h - 1, x + w, y + h, edge);
            context.fill(x, y + 1, x + 1, y + h - 1, edge);
            context.fill(x + w - 1, y + 1, x + w, y + h - 1, edge);
        } else if (element instanceof EntryListWidget<?> list) {
            // Option rows scroll, so clip the colour to the list.
            context.enableScissor(list.getX(), list.getY(), list.getX() + list.getWidth(), list.getY() + list.getHeight());
            for (Element child : list.children()) tint(context, child, module, mouseX, mouseY);
            context.disableScissor();
        } else if (element instanceof ParentElement parent) {
            for (Element child : parent.children()) tint(context, child, module, mouseX, mouseY);
        }
    }
}
