package dev.sevenix.mixin;

import dev.sevenix.Badge;
import dev.sevenix.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/Entity;"
            + "Lnet/minecraft/client/render/entity/state/EntityRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void rex$badge(Entity entity, EntityRenderState state, float tickProgress, CallbackInfo ci) {
        if (entity == MinecraftClient.getInstance().player && state.displayName != null
                && Modules.get("clienttag").enabled) {
            state.displayName = Badge.before(state.displayName);
        }
    }
}
