package dev.sevenix.mixin;

import dev.sevenix.Module;
import dev.sevenix.Modules;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Unique private static final String REX$ITEM = "renderItem(Lnet/minecraft/entity/LivingEntity;"
            + "Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;"
            + "Lnet/minecraft/client/util/math/MatrixStack;"
            + "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V";

    // The light level is the only int argument of this method.
    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true, require = 0)
    private int rex$glow(int light) {
        return Modules.get("handglow").enabled ? 0xF000F0 : light;
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), require = 0)
    private void rex$lower(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
            float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
            OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.push();
        float side = hand == Hand.MAIN_HAND ? 1f : -1f;
        Module view = Modules.get("viewmodel");
        if (view.enabled) matrices.translate(side * view.value * 0.3f, 0f, -view.value);
        Module height = Modules.get("itemheight");
        if (height.enabled) matrices.translate(0f, height.value, 0f);
        Module shield = Modules.get("lowshield");
        if (shield.enabled && item.isOf(Items.SHIELD)) matrices.translate(0f, -shield.value, 0f);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"), require = 0)
    private void rex$restore(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
            float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
            OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.pop();
    }

    // Scaling here, after the item is in position, shrinks it in place.
    @Inject(method = REX$ITEM, at = @At("HEAD"), require = 0)
    private void rex$small(LivingEntity entity, ItemStack stack, ItemDisplayContext mode, MatrixStack matrices,
            OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.push();
        Module small = Modules.get("smallitems");
        if (small.enabled && mode.isFirstPerson()) matrices.scale(small.value, small.value, small.value);
    }

    @Inject(method = REX$ITEM, at = @At("RETURN"), require = 0)
    private void rex$smallDone(LivingEntity entity, ItemStack stack, ItemDisplayContext mode, MatrixStack matrices,
            OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.pop();
    }
}
