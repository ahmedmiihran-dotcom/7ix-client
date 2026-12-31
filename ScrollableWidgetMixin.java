package dev.sevenix.mixin;

import dev.sevenix.Modules;
import dev.sevenix.SmoothScroll;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.client.gui.widget.ScrollableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ScrollableWidget.class)
public abstract class ScrollableWidgetMixin {
    @Shadow public abstract double getScrollY();

    @Shadow public abstract int getMaxScrollY();

    @Shadow protected abstract double getDeltaYPerScroll();

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true, require = 0)
    private void rex$smoothScroll(double mouseX, double mouseY, double horizontal, double vertical,
                                  CallbackInfoReturnable<Boolean> cir) {
        if (!Modules.get("smoothscroll").enabled || !((Object) this instanceof EntryListWidget<?> list)
                || !list.visible) return;
        SmoothScroll.scroll(this, getScrollY(), vertical * getDeltaYPerScroll(), getMaxScrollY());
        cir.setReturnValue(true);
    }
}
