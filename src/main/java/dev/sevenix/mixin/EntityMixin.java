package dev.sevenix.mixin;

import dev.sevenix.Extras;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While free looking, the mouse turns the camera and leaves the player facing forward. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true, require = 0)
    private void rex$freeLook(double deltaX, double deltaY, CallbackInfo ci) {
        if (!Extras.freeLooking || (Object) this != MinecraftClient.getInstance().player) return;
        Extras.lookYaw += (float) deltaX * 0.15f;
        Extras.lookPitch = Math.max(-90f, Math.min(90f, Extras.lookPitch + (float) deltaY * 0.15f));
        ci.cancel();
    }
}
