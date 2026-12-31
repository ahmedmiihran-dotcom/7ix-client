package dev.sevenix;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Numbers about your own fight and surroundings, shown by the text HUD modules. */
public final class Stats {
    private static int combo;
    private static long lastHit;
    private static long lastFight;
    private static double hitDistance = -1;
    private static int deaths;
    private static boolean wasDead;

    // The fight in progress, and the finished one shown on the card.
    private static long fightStart;
    private static int hits;
    private static int bestCombo;
    private static float damageTaken;
    private static float lastHealth;
    private static List<String> report = List.of();
    private static long reportAt;

    private static void startFight(long now) {
        if (fightStart != 0) return;
        fightStart = now;
        hits = 0;
        bestCombo = 0;
        damageTaken = 0;
    }

    private static void endFight(long now, boolean died) {
        if (fightStart == 0) return;
        long seconds = Math.max(0, (lastFight - fightStart) / 1000);
        // Fall damage alone is not a fight.
        if (hits > 0) {
            report = List.of(died ? "You died" : "Fight over", "Time " + seconds + "s", "Hits " + hits,
                    "Best combo " + bestCombo,
                    String.format(Locale.ROOT, "Health lost %.1f", damageTaken));
            reportAt = now;
        }
        fightStart = 0;
    }

    static int[] report(net.minecraft.client.gui.DrawContext context, MinecraftClient client, Module module) {
        List<String> lines = report;
        if (client.currentScreen instanceof HudEditorScreen) {
            lines = List.of("Fight over", "Time 24s", "Hits 11", "Best combo 4", "Health lost 9.5");
        } else if (System.currentTimeMillis() - reportAt > 10_000) {
            return new int[] {0, 0};
        }
        if (lines.isEmpty()) return new int[] {0, 0};
        return Modules.drawLines(context, client, module, lines);
    }

    private Stats() {}

    static void hit(Entity target) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!(target instanceof LivingEntity) || client.player == null) return;
        long now = System.currentTimeMillis();
        startFight(now);
        combo = now - lastHit < 3000 ? combo + 1 : 1;
        hits++;
        bestCombo = Math.max(bestCombo, combo);
        lastHit = lastFight = now;
        Vec3d eye = client.player.getCameraPosVec(1f);
        Box box = target.getBoundingBox();
        hitDistance = eye.distanceTo(new Vec3d(MathHelper.clamp(eye.x, box.minX, box.maxX),
                MathHelper.clamp(eye.y, box.minY, box.maxY), MathHelper.clamp(eye.z, box.minZ, box.maxZ)));
    }

    static void tick(MinecraftClient client) {
        if (client.player == null) {
            fightStart = 0;
            return;
        }
        long now = System.currentTimeMillis();
        float health = client.player.getHealth() + client.player.getAbsorptionAmount();
        if (client.player.hurtTime > 0) {
            combo = 0;
            startFight(now);
            lastFight = now;
        }
        if (fightStart != 0 && health < lastHealth) damageTaken += lastHealth - health;
        lastHealth = health;
        if (now - lastHit >= 3000) combo = 0;
        boolean dead = client.player.isDead();
        if (dead && !wasDead) {
            deaths++;
            endFight(now, true);
        }
        wasDead = dead;
        if (now - lastFight > 15_000) endFight(now, false);
    }

    private static List<String> line(String pattern, Object... values) {
        return List.of(String.format(Locale.ROOT, pattern, values));
    }

    static List<String> combo(MinecraftClient c) {
        return combo > 1 ? line("Combo %d", combo) : List.of();
    }

    static List<String> distance(MinecraftClient c) {
        return hitDistance < 0 || System.currentTimeMillis() - lastHit > 3000
                ? List.of() : line("Last hit %.2f m", hitDistance);
    }

    static List<String> combatTimer(MinecraftClient c) {
        long left = 15 - (System.currentTimeMillis() - lastFight) / 1000;
        return left > 0 ? line("In combat %ds", left) : List.of();
    }

    static List<String> deaths(MinecraftClient c) {
        return line("Deaths %d", deaths);
    }

    static List<String> lowHealth(MinecraftClient c) {
        return c.player.getHealth() <= 8f && !c.player.isDead() ? List.of("LOW HEALTH") : List.of();
    }

    static List<String> shield(MinecraftClient c) {
        if (c.player.isBlocking()) return List.of("Shield up");
        var stack = c.player.getOffHandStack();
        if (!stack.isOf(net.minecraft.item.Items.SHIELD)) return List.of();
        return c.player.getItemCooldownManager().getCooldownProgress(stack, 0f) > 0f
                ? List.of("Shield disabled") : List.of("Shield ready");
    }

    static List<String> netherCoords(MinecraftClient c) {
        boolean nether = c.world.getRegistryKey() == net.minecraft.world.World.NETHER;
        double factor = nether ? 8 : 0.125;
        return line("%s %d, %d", nether ? "Overworld" : "Nether",
                MathHelper.floor(c.player.getX() * factor), MathHelper.floor(c.player.getZ() * factor));
    }

    static List<String> blockInfo(MinecraftClient c) {
        if (!(c.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return List.of();
        BlockPos pos = hit.getBlockPos();
        return List.of(c.world.getBlockState(pos).getBlock().getName().getString(),
                pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
    }

    static List<String> entityInfo(MinecraftClient c) {
        Entity target = c.targetedEntity;
        if (target == null) return List.of();
        return List.of(target.getName().getString(), Registries.ENTITY_TYPE.getId(target.getType()).getPath());
    }

    static List<String> verticalSpeed(MinecraftClient c) {
        return line("Vertical %.1f b/s", (c.player.getY() - c.player.lastY) * 20);
    }
}
