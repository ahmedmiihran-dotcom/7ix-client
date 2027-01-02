package dev.sevenix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;

/** Outlines saturation on the hunger bar, and previews what the food in your hand would restore. */
public final class FoodHighlight {
    private static final Identifier OUTLINE = Identifier.of("sevenix", "textures/gui/food_outline.png");
    private static final Identifier FULL = Identifier.ofVanilla("hud/food_full");
    private static final Identifier HALF = Identifier.ofVanilla("hud/food_half");

    private FoodHighlight() {}

    public static void render(DrawContext context) {
        Module module = Modules.get("foodhighlight");
        MinecraftClient client = MinecraftClient.getInstance();
        if (!module.enabled || client.player == null || client.interactionManager == null
                || client.options.hudHidden || !client.interactionManager.hasStatusBars()
                || client.player.getVehicle() instanceof LivingEntity) {
            return;
        }
        int food = client.player.getHungerManager().getFoodLevel();
        float saturation = client.player.getHungerManager().getSaturationLevel();
        FoodComponent held = client.player.getStackInHand(Hand.MAIN_HAND).get(DataComponentTypes.FOOD);
        if (held == null) held = client.player.getStackInHand(Hand.OFF_HAND).get(DataComponentTypes.FOOD);
        int nutrition = 0;
        float gain = 0;
        if (held != null && client.player.canConsume(held.canAlwaysEat())) {
            nutrition = held.nutrition();
            gain = held.saturation();
        }
        draw(context, context.getScaledWindowWidth() / 2 + 91, context.getScaledWindowHeight() - 39,
                food, saturation, nutrition, gain, module.color);
    }

    /** {@code right} and {@code top} are where the game draws its hunger bar, which fills leftwards. */
    static void draw(DrawContext context, int right, int top, int food, float saturation,
            int nutrition, float gain, int color) {
        int foodAfter = Math.min(20, food + nutrition);
        float saturationAfter = Math.min(foodAfter, saturation + gain);
        // A slow pulse between faint and clear for everything that is only a preview.
        float pulse = 0.35f + 0.45f * (float) Math.abs(Math.sin(System.currentTimeMillis() / 350.0));
        int preview = ((int) (255 * pulse) << 24) | 0xFFFFFF;
        for (int i = 0; i < 10; i++) {
            int x = right - i * 8 - 9;
            if (foodAfter > food) {
                int points = foodAfter - i * 2;
                if (points >= 1 && food - i * 2 < 2) {
                    context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, points >= 2 ? FULL : HALF,
                            x, top, 9, 9, preview);
                }
            }
            if (saturationAfter > saturation) {
                int faded = ((int) ((color >>> 24) * pulse) << 24) | (color & 0xFFFFFF);
                outline(context, x, top, saturationAfter - i * 2, faded);
            }
            outline(context, x, top, saturation - i * 2, color);
        }
    }

    private static void outline(DrawContext context, int x, int y, float points, int color) {
        if (points <= 0.25f) return;
        // Half a point of the bar is the right-hand side of the drumstick.
        int from = points > 1f ? 0 : 4;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, OUTLINE, x + from, y, from, 0, 9 - from, 9,
                9, 9, color);
    }
}
