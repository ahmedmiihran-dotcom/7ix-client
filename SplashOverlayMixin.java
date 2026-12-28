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

        // Cover the window with the artwork and fill its painted bar with real progress.
        float scale = Math.max(width / 1672f, height / 941f);
        int w = Math.round(1672 * scale);
        int h = Math.round(941 * scale);
        int x = (width - w) / 2;
        int y = (height - h) / 2;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, Identifier.of("sevenix", "textures/gui/loading.png"),
                x, y, 0, 0, w, h, 1672, 941, 1672, 941, alpha << 24 | 0xFFFFFF);

        int left = x + Math.round(543 * scale);
        int right = x + Math.round(1132 * scale);
        int top = y + Math.round(750 * scale);
        int bottom = y + Math.round(768 * scale);
        context.fill(left, top, right, bottom, alpha << 24 | 0x14060A);
        context.fill(left, top, left + Math.round((right - left) * Math.min(1f, progress)), bottom,
                alpha << 24 | 0xE00035);
    }
}
