package arise;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

import java.util.*;

public class Arise implements ModInitializer {
    private static final int DURATION = 20 * 10;
    private static final int COOLDOWN = 20 * 30;

    private final Set<UUID> disabled = new HashSet<>();
    private final Map<UUID, Integer> activeUntil = new HashMap<>();
    private final Map<UUID, Integer> readyAt = new HashMap<>();
    private final Map<UUID, Deque<Boolean>> bags = new HashMap<>();

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> dispatcher.register(
                Commands.literal("arise")
                        .executes(ctx -> claim(ctx.getSource()))
                        .then(Commands.literal("toggle")
                                .executes(ctx -> toggle(ctx.getSource())))));

        // Stun slam rule: applies to every player, toggle or not.
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer attacker)) return InteractionResult.PASS;
            if (attacker.isSpectator() || attacker.onGround() || attacker.fallDistance < 1.5) return InteractionResult.PASS;
            if (!attacker.getMainHandItem().is(ItemTags.AXES)) return InteractionResult.PASS;
            if (!(entity instanceof LivingEntity target) || !target.isBlocking()) return InteractionResult.PASS;

            if (roll(attacker.getUUID())) {
                message(attacker, "Stun slam: HIT");
                return InteractionResult.PASS;
            }
            attacker.level().playSound(null, attacker.blockPosition(),
                    SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 1f, 1f);
            message(attacker, "Stun slam: MISS");
            return InteractionResult.FAIL;
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            activeUntil.clear();
            readyAt.clear();
            bags.clear();
            disabled.clear();
        });
    }

    /** Exactly 3 hits in every 10 attempts, in random order. */
    private boolean roll(UUID id) {
        Deque<Boolean> bag = bags.computeIfAbsent(id, k -> new ArrayDeque<>());
        if (bag.isEmpty()) {
            List<Boolean> fresh = new ArrayList<>();
            for (int i = 0; i < 10; i++) fresh.add(i < 3);
            Collections.shuffle(fresh);
            bag.addAll(fresh);
        }
        return bag.pop();
    }

    private int claim(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        UUID id = player.getUUID();
        int now = source.getServer().getTickCount();

        if (disabled.contains(id)) return fail(player, "Arise is OFF. Use /arise toggle first.");
        if (!player.isAlive() || player.isSpectator()) return fail(player, "You can't claim a stance right now.");
        if (activeUntil.getOrDefault(id, 0) > now) return fail(player, "Stance already claimed.");
        int wait = readyAt.getOrDefault(id, 0) - now;
        if (wait > 0) return fail(player, "Cooldown: " + (wait + 19) / 20 + "s");

        activeUntil.put(id, now + DURATION);
        readyAt.put(id, now + COOLDOWN);
        player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, DURATION, 0));
        player.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                player.getX(), player.getY() + 1, player.getZ(), 40, 0.4, 0.8, 0.4, 0.02);
        message(player, "ARISE! Stance claimed.");
        return 1;
    }

    private int toggle(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        UUID id = player.getUUID();
        boolean enabled = disabled.remove(id);
        if (!enabled) disabled.add(id);
        message(player, enabled ? "Arise Enabled" : "Arise Disabled");
        return 1;
    }

    private static int fail(ServerPlayer player, String text) {
        message(player, text);
        return 0;
    }

    private static void message(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }
}
