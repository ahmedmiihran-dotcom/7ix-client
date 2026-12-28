package dev.sevenix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;

/** Hotbar-style armor slots in the manner of uku's Armor HUD, written for Rexcess1ve. */
public final class ArmorBar {
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private ArmorBar() {}

    static int[] render(DrawContext context, MinecraftClient client, Module module) {
        for (int i = 0; i < SLOTS.length; i++) {
            int x = i * 20;
            if (module.background) Draw.round(context, x, 0, 22, 22, 4, module.bgColor);
            ItemStack stack = client.player.getEquippedStack(SLOTS[i]);
            if (stack.isEmpty()) continue;
            context.drawItem(stack, x + 3, 3);
            context.drawStackOverlay(client.textRenderer, stack, x + 3, 3);
            boolean low = stack.isDamageable()
                    && (stack.getMaxDamage() - stack.getDamage()) * 5 <= stack.getMaxDamage();
            // Blinking mark above any piece at 20% or less.
            if (low && System.currentTimeMillis() / 400 % 2 == 0) {
                Draw.round(context, x + 8, -10, 6, 9, 2, 0xFFE00035);
                context.fill(x + 10, -8, x + 12, -5, 0xFFFFFFFF);
                context.fill(x + 10, -4, x + 12, -3, 0xFFFFFFFF);
            }
        }
        return new int[] {82, 22};
    }
}
