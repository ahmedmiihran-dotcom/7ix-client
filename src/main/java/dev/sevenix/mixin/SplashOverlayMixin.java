package dev.sevenix.mixin;

import dev.sevenix.Brand;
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
        Brand.embers(context, 0, h / 3, w, h * 2 / 3, 36, alpha / 2);
        Brand.mark(context, w / 2, h / 2 - Math.round(60 * k), Math.round(120 * k), a | Brand.RED);
        int word = Math.round(34 * k);
        Brand.wordmark(context, (w - Brand.wordmarkWidth(word)) / 2, h / 2 + Math.round(24 * k), word, a | Brand.WHITE);

        // The bar and number follow the game's own reload progress.
        float shown = reloadCompleteTime > -1L ? 1f : Math.max(0f, Math.min(1f, progress));
        int left = w / 2 - Math.round(140 * k);
        int right = w / 2 + Math.round(140 * k);
        int top = h / 2 + Math.round(110 * k);
        int bottom = top + Math.max(2, Math.round(4 * k));
        context.fill(left, top, right, bottom, a | 0x2E2427);
        context.fill(left, top, left + Math.round((right - left) * shown), bottom, a | Brand.RED);
        Brand.percent(context, (int) (shown * 100), w / 2, bottom + Math.round(12 * k), Math.round(22 * k), a | Brand.GREY);
        context.getMatrices().popMatrix();
    }
}
