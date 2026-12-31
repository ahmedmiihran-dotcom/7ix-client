package dev.sevenix.mixin;

import dev.sevenix.SmoothScroll;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.client.gui.widget.ScrollableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntryListWidget.class)
public abstract class EntryListWidgetMixin {
    @Inject(method = "renderWidget", at = @At("HEAD"), require = 0)
    private void rex$easeScroll(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ScrollableWidget list = (ScrollableWidget) (Object) this;
        double next = SmoothScroll.next(list, list.getScrollY());
        if (next >= 0) list.setScrollY(next);
    }
}
