package dev.sevenix;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** ArmorPlus: title and sound when armor is nearly broken or totems run out. Toggle with /ap on or off. */
public final class ArmorAlert {
    private static final int REPEAT_TICKS = 100;
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static int cooldown;

    private ArmorAlert() {}

    public static void registerCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(literal("ap")
                .then(literal("on").executes(context -> set(true)))
                .then(literal("off").executes(context -> set(false)))));
    }

    private static int set(boolean on) {
        Module module = Modules.get("armorwarn");
        if (module.enabled != on) module.toggle();
        Config.save();
        cooldown = 0;
        return 1;
    }

    public static boolean armorLow(MinecraftClient client) {
        float limit = Modules.get("armorwarn").value / 100f;
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = client.player.getEquippedStack(slot);
            if (stack.isDamageable() && stack.getMaxDamage() - stack.getDamage() <= stack.getMaxDamage() * limit) {
                return true;
            }
        }
        return false;
    }

    public static void tick(MinecraftClient client) {
        if (cooldown > 0) cooldown--;
        if (client.player == null || !Modules.get("armorwarn").enabled || cooldown > 0) return;

        int totems = 0;
        for (int i = 0; i < client.player.getInventory().size(); i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isOf(Items.TOTEM_OF_UNDYING)) totems += stack.getCount();
        }
        boolean armor = armorLow(client);
        if (!armor && totems > 1) return;

        String totemText = totems == 0 ? "NO TOTEMS!" : "LAST TOTEM";
        client.inGameHud.setTitle(Text.literal(armor ? "ARMOR LOW" : totemText)
                .formatted(Formatting.RED, Formatting.BOLD));
        client.inGameHud.setSubtitle(armor && totems <= 1
                ? Text.literal(totemText).formatted(Formatting.GOLD) : Text.empty());
        client.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.9f, 0.7f);
        cooldown = REPEAT_TICKS;
    }
}
