package dev.sevenix;

import dev.sevenix.mixin.OverlayTextureAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

/** Recolours the flash on hurt entities by repainting the top half of the game's overlay texture. */
public final class HitColor {
    /** Minecraft's own flash: red at about 30% strength. */
    public static final int VANILLA = 0x4DFF0000;
    private static int applied = VANILLA;

    private HitColor() {}

    public static void tick(MinecraftClient client) {
        Module module = Modules.get("hitcolor");
        int wanted = module.enabled ? module.color : VANILLA;
        if (wanted == applied) return;
        NativeImageBackedTexture texture =
                ((OverlayTextureAccessor) client.gameRenderer.getOverlayTexture()).rex$texture();
        NativeImage image = texture.getImage();
        if (image == null) return;
        // The game reads this alpha backwards: it is how much of the entity still shows through.
        int pixel = ((255 - (wanted >>> 24)) << 24) | (wanted & 0xFFFFFF);
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) image.setColorArgb(x, y, pixel);
        }
        texture.upload();
        applied = wanted;
    }
}
