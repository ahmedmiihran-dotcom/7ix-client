package dev.sevenix.mixin;

import dev.sevenix.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hold Shift and drag over slots to quick-move each stack you pass, like Mouse Tweaks. */
@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
    @Shadow @Final protected ScreenHandler handler;

    @Shadow protected abstract void onMouseClick(Slot slot, int slotId, int button, SlotActionType actionType);

    @Shadow private Slot getSlotAt(double x, double y) {
        throw new AssertionError();
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true, require = 0)
    private void rex$shiftDrag(Click click, double offsetX, double offsetY, CallbackInfoReturnable<Boolean> cir) {
        if (!Modules.get("shiftdrag").enabled || click.button() != 0 || !handler.getCursorStack().isEmpty()) return;
        var window = MinecraftClient.getInstance().getWindow();
        if (!InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                && !InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_SHIFT)) return;
        Slot slot = getSlotAt(click.x(), click.y());
        // A moved slot is left empty, so each stack is only sent once.
        if (slot != null && slot.hasStack()) onMouseClick(slot, slot.id, 0, SlotActionType.QUICK_MOVE);
        cir.setReturnValue(true);
    }
}
