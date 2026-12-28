package dev.sevenix.mixin;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the Rexcess1ve artwork and a live progress bar over the vanilla loading screen. */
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
        context.fill(0, 0, width, height, alpha << 24 | 0x050203);

        // Artwork size in texture pixels.
        int texW = 864;
        int texH = 1256;
        int h = height;
        int w = h * texW / texH;
        int x = (width - w) / 2;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, Identifier.of("sevenix", "textures/gui/loading.png"),
                x, 0, 0, 0, w, h, texW, texH, texW, texH, alpha << 24 | 0xFFFFFF);

        // The bar sits where the artwork drew its own.
        int left = x + w * 21 / 100;
        int right = x + w * 80 / 100;
        int top = h * 81 / 100;
        int bottom = h * 84 / 100;
        context.fill(left, top, right, bottom, alpha << 24 | 0x1A0A0D);
        context.fill(left + 1, top + 1, left + 1 + Math.round((right - left - 2) * Math.min(1f, progress)),
                bottom - 1, alpha << 24 | 0xE00035);
    }
}
