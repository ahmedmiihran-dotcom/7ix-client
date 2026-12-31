package dev.sevenix.mixin;

import dev.sevenix.Brand;
import dev.sevenix.Draw;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the Rexcess1ve mark and a live progress bar over the vanilla loading screen. */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;

    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private void rex$loading(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        float done = reloadCompleteTime > -1L ? (Util.getMeasuringTimeMs() - reloadCompleteTime) / 1000f : 0f;
        int alpha = Math.round(255 * Math.max(0f, Math.min(1f, 1f - done)));
        if (alpha < 8) return;
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        float pixels = MinecraftClient.getInstance().getWindow().getScaleFactor();
        int w = Math.round(width * pixels);
        int h = Math.round(height * pixels);
        float k = Math.min(w / 1280f, h / 720f);
        int a = alpha << 24;

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(1f / pixels, 1f / pixels);
        context.fill(0, 0, w, h, a | Brand.BG);
        Brand.background(context, "loading_bg", w, h, a | 0xFFFFFF);
        Brand.embers(context, 0, h / 3, w, h * 2 / 3, 36, alpha / 2);
        Brand.mark(context, w / 2, h / 2 - Math.round(95 * k), Math.round(150 * k), a | Brand.RED);
        int word = Math.round(54 * k);
        Brand.wordmark(context, (w - Brand.wordmarkWidth(word)) / 2, h / 2 - Math.round(2 * k), word, a | Brand.WHITE);

        // The bar and number follow the game's own reload progress.
        float shown = reloadCompleteTime > -1L ? 1f : Math.max(0f, Math.min(1f, progress));
        int left = w / 2 - Math.round(200 * k);
        int length = Math.round(400 * k);
        int top = h / 2 + Math.round(120 * k);
        int thick = Math.max(4, Math.round(12 * k));
        Draw.round(context, left, top, length, thick, thick / 2, (alpha * 150 / 255) << 24);
        int filled = Math.round(length * shown);
        if (filled >= thick) Draw.round(context, left, top, filled, thick, thick / 2, a | Brand.RED);
        Brand.percent(context, (int) (shown * 100), w / 2, top + thick + Math.round(14 * k), Math.round(28 * k),
                a | 0xDCCDD0);
        context.getMatrices().popMatrix();
    }
}
