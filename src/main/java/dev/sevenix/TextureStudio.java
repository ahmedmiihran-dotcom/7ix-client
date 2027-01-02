package dev.sevenix;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.util.Identifier;

/**
 * Recolours chosen items and blocks, starting from whatever textures the player's packs provide,
 * and saves the result as an ordinary resource pack.
 */
public final class TextureStudio {
    private static final String FOLDER = "Rexcess1ve Studio";
    private static final String PACK_ID = "file/" + FOLDER;

    public record Group(String id, String name, List<String> textures) {}

    public static final List<Group> GROUPS = List.of(
            new Group("swords", "Swords", tools("sword")),
            new Group("pickaxes", "Pickaxes", tools("pickaxe")),
            new Group("axes", "Axes", tools("axe")),
            new Group("totem", "Totem", List.of("item/totem_of_undying")),
            new Group("apples", "Golden apples", List.of("item/golden_apple")),
            new Group("pearls", "Ender pearls", List.of("item/ender_pearl")),
            new Group("crystals", "End crystals", List.of("item/end_crystal", "entity/end_crystal/end_crystal")),
            new Group("obsidian", "Obsidian", List.of("block/obsidian")));

    private static String sampled = "";
    private static int[] sample = new int[0];

    private TextureStudio() {}

    private static List<String> tools(String tool) {
        List<String> out = new ArrayList<>();
        for (String tier : new String[] {"diamond", "netherite", "iron", "golden", "copper", "stone", "wooden"}) {
            out.add("item/" + tier + "_" + tool);
        }
        return out;
    }

    /** Keeps each pixel's shading and gives it the chosen colour. Tool handles stay wooden. */
    public static int tint(int pixel, int color, boolean keepHandle) {
        int alpha = pixel >>> 24;
        if (alpha == 0) return pixel;
        float[] from = Color.RGBtoHSB(pixel >> 16 & 255, pixel >> 8 & 255, pixel & 255, null);
        if (keepHandle && from[0] > 0.04f && from[0] < 0.13f && from[1] > 0.4f) return pixel;
        float[] to = Color.RGBtoHSB(color >> 16 & 255, color >> 8 & 255, color & 255, null);
        // Pale highlights stay pale, so the shape still reads.
        float saturation = to[1] * (from[2] > 0.9f ? 0.55f : 1f);
        float brightness = Math.min(1f, from[2] * (0.35f + 0.75f * to[2]));
        return (alpha << 24) | (Color.HSBtoRGB(to[0], saturation, brightness) & 0xFFFFFF);
    }

    public static boolean isTool(Group group) {
        return group.id().equals("swords") || group.id().equals("pickaxes") || group.id().equals("axes");
    }

    /** The first 16x16 pixels of a group's first texture, for the live preview. */
    public static int[] sample(MinecraftClient client, Group group) {
        if (sampled.equals(group.id())) return sample;
        sampled = group.id();
        sample = new int[0];
        Resource resource = original(client, png(group.textures().getFirst()));
        if (resource == null) return sample;
        try (InputStream in = resource.getInputStream(); NativeImage image = NativeImage.read(in)) {
            int step = Math.max(1, image.getWidth() / 16);
            sample = new int[256];
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    sample[y * 16 + x] = image.getColorArgb(
                            Math.min(image.getWidth() - 1, x * step), Math.min(image.getHeight() - 1, y * step));
                }
            }
        } catch (IOException e) {
            sample = new int[0];
        }
        return sample;
    }

    /** Writes the pack for every group that has a colour, then reloads. Returns a line for the menu. */
    public static String apply(MinecraftClient client) {
        GuiSettings gui = GuiSettings.get();
        Path root = client.getResourcePackDir().resolve(FOLDER);
        try {
            Path assets = root.resolve("assets/minecraft/textures");
            Files.createDirectories(assets);
            Files.writeString(root.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"Your Texture Studio colours\","
                    + "\"pack_format\":75,\"min_format\":[75,0],\"max_format\":[75,0]}}");
            for (Group group : GROUPS) {
                Integer color = gui.tints.get(group.id());
                for (String texture : group.textures()) {
                    Path target = assets.resolve(texture + ".png");
                    Path targetMeta = assets.resolve(texture + ".png.mcmeta");
                    Files.deleteIfExists(target);
                    Files.deleteIfExists(targetMeta);
                    Resource resource = color == null ? null : original(client, png(texture));
                    if (resource == null) continue;
                    Files.createDirectories(target.getParent());
                    try (InputStream in = resource.getInputStream(); NativeImage image = NativeImage.read(in)) {
                        for (int y = 0; y < image.getHeight(); y++) {
                            for (int x = 0; x < image.getWidth(); x++) {
                                image.setColorArgb(x, y, tint(image.getColorArgb(x, y), color, isTool(group)));
                            }
                        }
                        image.writeTo(target);
                    }
                    // Animated textures need their timing file beside them.
                    Resource meta = original(client, Identifier.ofVanilla("textures/" + texture + ".png.mcmeta"));
                    if (meta != null && meta.getPackId().equals(resource.getPackId())) {
                        try (InputStream in = meta.getInputStream()) {
                            Files.copy(in, targetMeta);
                        }
                    }
                }
            }
        } catch (IOException e) {
            return "Could not write the pack";
        }
        ResourcePackManager manager = client.getResourcePackManager();
        manager.scanPacks();
        if (manager.getEnabledIds().contains(PACK_ID)) {
            client.reloadResources();
        } else {
            manager.enable(PACK_ID);
            client.options.refreshResourcePacks(manager);
        }
        return "Applied";
    }

    private static Identifier png(String texture) {
        return Identifier.ofVanilla("textures/" + texture + ".png");
    }

    /** The texture as it looks without this studio's own pack. */
    private static Resource original(MinecraftClient client, Identifier id) {
        List<Resource> all = client.getResourceManager().getAllResources(id);
        for (int i = all.size() - 1; i >= 0; i--) {
            if (!all.get(i).getPackId().equals(PACK_ID)) return all.get(i);
        }
        return null;
    }
}
