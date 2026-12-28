package dev.sevenix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** A movable, resizable replacement for the large totem pop. */
public final class TotemPop {
    private static final long DURATION_MS = 1200;
    private static long poppedAt;

    private TotemPop() {}

    public static void trigger() {
        poppedAt = System.currentTimeMillis();
    }

    static int[] render(DrawContext context, MinecraftClient client, Module module) {
        float t = (System.currentTimeMillis() - poppedAt) / (float) DURATION_MS;
        boolean editing = client.currentScreen instanceof HudEditorScreen;
        if (t < 1f || editing) {
            // Grows quickly, holds, then shrinks away.
            float grow = editing ? 1f : Math.min(1f, Math.min(t * 6f, (1f - t) * 4f));
            float size = 3f * grow;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(24f - 8f * size, 24f - 8f * size);
            context.getMatrices().scale(size, size);
            context.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), 0, 0);
            context.getMatrices().popMatrix();
        }
        return new int[] {48, 48};
    }
}
