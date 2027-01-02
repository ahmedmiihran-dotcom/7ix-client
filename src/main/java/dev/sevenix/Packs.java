package dev.sevenix;

import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** The texture packs shipped with the client, and the player's own, switched on and off from the menu. */
public final class Packs {
    public record Entry(String id, String name, boolean builtIn) {}

    private static final String[][] BUILT_IN = {
        {"mini_tools", "Mini Tools"},
        {"full_grass", "Full Grass"},
        {"blood_trail", "Blood Trail by Jec"},
    };

    private Packs() {}

    public static void register() {
        FabricLoader.getInstance().getModContainer("sevenix").ifPresent(mod -> {
            for (String[] pack : BUILT_IN) {
                ResourceManagerHelper.registerBuiltinResourcePack(Identifier.of("sevenix", pack[0]), mod,
                        Text.literal(pack[1]), ResourcePackActivationType.NORMAL);
            }
        });
    }

    /** Built-in packs first, then the zips and folders in the resourcepacks folder. */
    public static List<Entry> list(MinecraftClient client) {
        return client.getResourcePackManager().getProfiles().stream()
                .filter(p -> p.getId().startsWith("sevenix:") || p.getId().startsWith("file/"))
                .map(Packs::entry)
                .sorted(Comparator.comparing((Entry e) -> !e.builtIn()).thenComparing(Entry::name))
                .toList();
    }

    private static Entry entry(ResourcePackProfile profile) {
        String name = profile.getDisplayName().getString().replaceAll("\u00a7.", "");
        if (name.endsWith(".zip")) name = name.substring(0, name.length() - 4);
        return new Entry(profile.getId(), name, profile.getId().startsWith("sevenix:"));
    }

    public static boolean enabled(MinecraftClient client, Entry pack) {
        return client.getResourcePackManager().getEnabledIds().contains(pack.id());
    }

    /** Switches a pack and reloads the game's textures. */
    public static void toggle(MinecraftClient client, Entry pack) {
        ResourcePackManager manager = client.getResourcePackManager();
        if (enabled(client, pack)) {
            manager.disable(pack.id());
        } else {
            manager.enable(pack.id());
        }
        client.options.refreshResourcePacks(manager);
    }
}
