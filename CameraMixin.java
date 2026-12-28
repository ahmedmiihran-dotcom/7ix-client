package dev.sevenix.mixin;

import dev.sevenix.Extras;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float rex$yaw(float yaw) {
        return Extras.freeLooking ? Extras.lookYaw : yaw;
    }

    @ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private float rex$pitch(float pitch) {
        return Extras.freeLooking ? Extras.lookPitch : pitch;
    }
}
