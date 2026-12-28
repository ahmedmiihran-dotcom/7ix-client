package dev.sevenix.mixin;

import dev.sevenix.Extras;
import dev.sevenix.Module;
import dev.sevenix.Modules;
import dev.sevenix.TotemPop;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Unique private float rex$zoom = 1f;
    @Unique private long rex$last;

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void rex$fov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (!changingFov) return;
        MinecraftClient client = MinecraftClient.getInstance();
        float fov = cir.getReturnValueF();

        Module custom = Modules.get("fov");
        if (custom.enabled) fov *= custom.value / client.options.getFov().getValue();

        Module zoom = Modules.get("zoom");
        boolean held = zoom.enabled && zoom.key > 0 && client.currentScreen == null
                && InputUtil.isKeyPressed(client.getWindow(), zoom.key);
        long now = System.nanoTime();
        float seconds = Math.min(0.1f, (now - rex$last) / 1_000_000_000f);
        rex$last = now;
        rex$zoom += ((held ? zoom.value : 1f) - rex$zoom) * Math.min(1f, seconds * 12f);

        Extras.worldFov = Math.min(175f, fov / rex$zoom);
        cir.setReturnValue(Extras.worldFov);
    }

    @Inject(method = "showFloatingItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void rex$totem(ItemStack floatingItem, CallbackInfo ci) {
        if (floatingItem.isOf(Items.TOTEM_OF_UNDYING) && Modules.get("totemanim").enabled) {
            TotemPop.trigger();
            ci.cancel();
        }
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void rex$noHurtCamera(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        if (Modules.get("nohurtcam").enabled) ci.cancel();
    }
}
