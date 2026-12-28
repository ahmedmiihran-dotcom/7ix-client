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

    private Stats() {}

    static void hit(Entity target) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!(target instanceof LivingEntity) || client.player == null) return;
        long now = System.currentTimeMillis();
        combo = now - lastHit < 3000 ? combo + 1 : 1;
        lastHit = lastFight = now;
        Vec3d eye = client.player.getCameraPosVec(1f);
        Box box = target.getBoundingBox();
        hitDistance = eye.distanceTo(new Vec3d(MathHelper.clamp(eye.x, box.minX, box.maxX),
                MathHelper.clamp(eye.y, box.minY, box.maxY), MathHelper.clamp(eye.z, box.minZ, box.maxZ)));
    }

    static void tick(MinecraftClient client) {
        if (client.player == null) return;
        if (client.player.hurtTime > 0) {
            combo = 0;
            lastFight = System.currentTimeMillis();
        }
        if (System.currentTimeMillis() - lastHit >= 3000) combo = 0;
        boolean dead = client.player.isDead();
        if (dead && !wasDead) deaths++;
        wasDead = dead;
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
