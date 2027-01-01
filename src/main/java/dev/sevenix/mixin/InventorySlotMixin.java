package dev.sevenix.mixin;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the slot artwork behind your own 36 inventory slots. */
@Mixin(HandledScreen.class)
public abstract class InventorySlotMixin {
    @Inject(method = "drawSlot", at = @At("HEAD"), require = 0)
    private void rex$slotArt(DrawContext context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        int index = slot.getIndex();
        if (!(slot.inventory instanceof PlayerInventory) || index < 0 || index >= 36) return;
        // 20 px cells in a 9 x 3 sheet; the middle 18 px match a vanilla slot. The hotbar uses the last row.
        int row = index < 9 ? 2 : index / 9 - 1;
        context.drawTexture(RenderPipelines.GUI_TEXTURED,
                Identifier.of("sevenix", "textures/gui/inventory_widget.png"),
                slot.x - 1, slot.y - 1, index % 9 * 20 + 1, row * 20 + 1, 18, 18, 180, 60);
    }
}
