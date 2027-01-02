package dev.sevenix;

import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class SevenixClient implements ClientModInitializer {
    static KeyBinding menuKey;
    private static final Set<Module> heldKeys = new HashSet<>();

    @Override
    public void onInitializeClient() {
        Modules.init();
        Config.migrate();
        Config.load();
        ArmorAlert.registerCommand();
        Extras.register();
        Packs.register();

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.sevenix.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.create(Identifier.of("sevenix", "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new ClickGuiScreen());
            }
            handleModuleKeys(client);
            Modules.tick(client);
            HitColor.tick(client);
            Visuals.tick(client);
            Fx.tick(client);
            Stats.tick(client);
            ArmorAlert.tick(client);
            Extras.tick(client);
        });

        HudElementRegistry.addLast(Identifier.of("sevenix", "hud"),
                (context, tickCounter) -> Modules.renderHud(context));

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> Config.save());
    }

    private static void handleModuleKeys(MinecraftClient client) {
        for (Module module : Modules.ALL) {
            // The zoom key is held, not toggled.
            if (module.key == GLFW.GLFW_KEY_UNKNOWN || module.id.equals("zoom") || module.id.equals("freelook")) continue;
            boolean down = InputUtil.isKeyPressed(client.getWindow(), module.key);
            if (!down) {
                heldKeys.remove(module);
            } else if (heldKeys.add(module) && client.currentScreen == null) {
                module.toggle();
                Config.save();
            }
        }
    }
}
