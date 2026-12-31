package dev.sevenix;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Smooth cosmetic effects (China hat, jump circles, trails, hit particles) drawn on the HUD
 * by projecting world points. Every piece is raycast against blocks, so nothing shows through walls.
 */
public final class Fx {
    private record Mark(Vec3d pos, long at) {}

    private record Spark(Vec3d start, Vec3d speed, long at) {}

    private static final ArrayDeque<Mark> TRAIL = new ArrayDeque<>();
    private static final List<Mark> RINGS = new ArrayList<>();
    private static final List<Spark> SPARKS = new ArrayList<>();
    private static final int[][] EDGES = {
        {0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
    private static final long TRAIL_MS = 700;
    private static final long RING_MS = 800;
    private static final long SPARK_MS = 650;
    private static boolean wasOnGround = true;
    private static Object world;

    private static Vec3d eye, right, up, forward;
    private static double focal, width, height;

    private Fx() {}

    static void hit(Entity target) {
        Module module = Modules.get("hitparticles");
        if (!module.enabled) return;
        Vec3d center = target.getBoundingBox().getCenter();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < Math.round(module.value) && SPARKS.size() < 200; i++) {
            Vec3d speed = new Vec3d(random.nextDouble(-2, 2), random.nextDouble(0.5, 3), random.nextDouble(-2, 2));
            SPARKS.add(new Spark(center, speed, System.currentTimeMillis()));
        }
    }

    static void tick(MinecraftClient client) {
        if (client.world != world) {
            world = client.world;
            TRAIL.clear();
            RINGS.clear();
            SPARKS.clear();
        }
        if (client.player == null || client.world == null || client.isPaused()) return;
        long now = System.currentTimeMillis();
        Vec3d feet = client.player.getLerpedPos(1f);
        boolean onGround = client.player.isOnGround();

        Mark newest = TRAIL.peekLast();
        if (Modules.get("trails").enabled && (newest == null || newest.pos.squaredDistanceTo(feet) > 0.01)) {
            TRAIL.addLast(new Mark(feet, now));
        }
        if (Modules.get("jumpcircles").enabled && wasOnGround && !onGround && client.options.jumpKey.isPressed()) {
            RINGS.add(new Mark(feet, now));
        }
        wasOnGround = onGround;

        while (!TRAIL.isEmpty() && now - TRAIL.peekFirst().at > TRAIL_MS) TRAIL.removeFirst();
        RINGS.removeIf(ring -> now - ring.at > RING_MS);
        SPARKS.removeIf(spark -> now - spark.at > SPARK_MS);
    }

    static void render(DrawContext context, RenderTickCounter counter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.currentScreen != null) return;

        // Use the camera, not the player, so third person and free look line up.
        Camera camera = client.gameRenderer.getCamera();
        eye = camera.getCameraPos();
        double yaw = Math.toRadians(camera.getYaw());
        double pitch = Math.toRadians(camera.getPitch());
        forward = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        up = new Vec3d(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
        float pixels = client.getWindow().getScaleFactor();
        width = context.getScaledWindowWidth() * pixels;
        height = context.getScaledWindowHeight() * pixels;
        double fov = Extras.worldFov > 0 ? Extras.worldFov : client.options.getFov().getValue();
        focal = height / 2 / Math.tan(Math.toRadians(fov) / 2);

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(1f / pixels, 1f / pixels);
        long now = System.currentTimeMillis();

        Module hat = Modules.get("chinahat");
        if (hat.enabled && !client.options.getPerspective().isFirstPerson()) {
            Vec3d base = client.player.getLerpedPos(counter.getTickProgress(false))
                    .add(0, client.player.getHeight() + 0.02, 0);
            Vec3d apex = base.add(0, 0.3, 0);
            if (visible(client, apex)) {
                int sides = 64;
                for (int i = 0; i < sides; i++) {
                    Vec3d a = around(base, hat.value, i, sides);
                    line(context, a, apex, alpha(hat.color, 0x60), 2);
                    line(context, a, around(base, hat.value, i + 1, sides), alpha(hat.color, 0xFF), 3);
                }
            }
        }

        Module circles = Modules.get("jumpcircles");
        for (Mark ring : RINGS) {
            float age = Math.min(1f, (now - ring.at) / (float) RING_MS);
            double radius = circles.value * (0.3 + 0.7 * (1 - (1 - age) * (1 - age)));
            int color = alpha(circles.color, Math.round(255 * (1 - age)));
            Vec3d center = ring.pos.add(0, 0.03, 0);
            for (int i = 0; i < 48; i++) {
                Vec3d a = around(center, radius, i, 48);
                if (visible(client, a)) line(context, a, around(center, radius, i + 1, 48), color, 3);
            }
        }

        Module trails = Modules.get("trails");
        Mark before = null;
        for (Mark mark : TRAIL) {
            // Teleports would otherwise draw a line across the world.
            if (before != null && before.pos.squaredDistanceTo(mark.pos) < 9) {
                float left = Math.max(0f, 1f - (now - mark.at) / (float) TRAIL_MS);
                Vec3d a = before.pos.add(0, 0.1, 0);
                Vec3d b = mark.pos.add(0, 0.1, 0);
                if (visible(client, b)) line(context, a, b, alpha(trails.color, Math.round(220 * left)), 4);
            }
            before = mark;
        }

        Module sparks = Modules.get("hitparticles");
        for (Spark spark : SPARKS) {
            double t = (now - spark.at) / 1000.0;
            Vec3d pos = spark.start.add(spark.speed.multiply(t)).add(0, -4 * t * t, 0);
            Vec3d c = toCamera(pos);
            if (c.z < 0.2 || !visible(client, pos)) continue;
            float left = Math.max(0f, 1f - (now - spark.at) / (float) SPARK_MS);
            int size = (int) Math.max(4, Math.min(24, 0.07 * focal / c.z));
            int x = (int) Math.round(width / 2 + c.x * focal / c.z);
            int y = (int) Math.round(height / 2 - c.y * focal / c.z);
            glow(context, x, y, size, alpha(sparks.color, Math.round(255 * left)));
        }
        hitboxes(context, client, counter.getTickProgress(false));
        context.getMatrices().popMatrix();
    }

    /** Outlines drawn at the real hitbox size; reach and hit detection are untouched. */
    private static void hitboxes(DrawContext context, MinecraftClient client, float tickDelta) {
        Module module = Modules.get("hitboxes");
        if (!module.enabled) return;
        int color = alpha(module.color, 0xE0);
        int thickness = Math.round(module.value);
        for (Entity entity : client.world.getEntities()) {
            // Invisible entities stay hidden.
            if (entity == client.player || entity.isInvisible() || entity.squaredDistanceTo(eye) > 48 * 48) continue;
            Vec3d now = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
            Box box = entity.getBoundingBox().offset(entity.getLerpedPos(tickDelta).subtract(now));
            Vec3d[] c = new Vec3d[8];
            for (int i = 0; i < 8; i++) {
                c[i] = new Vec3d((i & 1) == 0 ? box.minX : box.maxX, (i & 4) == 0 ? box.minY + 0.02 : box.maxY,
                        (i & 2) == 0 ? box.minZ : box.maxZ);
            }
            for (int[] edge : EDGES) {
                // Edge by edge, so the part behind a wall is left out.
                if (visible(client, c[edge[0]].lerp(c[edge[1]], 0.5))) {
                    line(context, c[edge[0]], c[edge[1]], color, thickness);
                }
            }
        }
    }

    /** A small four pointed star with a soft halo. */
    private static void glow(DrawContext context, int x, int y, int size, int color) {
        Draw.round(context, x - size, y - size, size * 2, size * 2, size, (color >>> 24) / 4 << 24 | color & 0xFFFFFF);
        Draw.round(context, x - size / 2, y - size / 2, size, size, size / 2, color);
        context.fill(x - size, y - 1, x + size, y + 1, color);
        context.fill(x - 1, y - size, x + 1, y + size, color);
    }

    private static int alpha(int color, int alpha) {
        return Math.max(0, Math.min(255, alpha)) << 24 | color & 0xFFFFFF;
    }

    private static Vec3d around(Vec3d center, double radius, int step, int steps) {
        double a = Math.PI * 2 * step / steps;
        return center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
    }

    private static boolean visible(MinecraftClient client, Vec3d point) {
        return client.world.raycast(new RaycastContext(eye, point, RaycastContext.ShapeType.VISUAL,
                RaycastContext.FluidHandling.NONE, client.player)).getType() == HitResult.Type.MISS;
    }

    private static Vec3d toCamera(Vec3d point) {
        Vec3d d = point.subtract(eye);
        return new Vec3d(d.dotProduct(right), d.dotProduct(up), d.dotProduct(forward));
    }

    private static void line(DrawContext context, Vec3d from, Vec3d to, int color, int thickness) {
        Vec3d a = toCamera(from);
        Vec3d b = toCamera(to);
        double near = 0.1;
        if (a.z < near && b.z < near) return;
        if (a.z < near) a = a.lerp(b, (near - a.z) / (b.z - a.z));
        if (b.z < near) b = b.lerp(a, (near - b.z) / (a.z - b.z));
        double ax = width / 2 + a.x * focal / a.z;
        double ay = height / 2 - a.y * focal / a.z;
        double bx = width / 2 + b.x * focal / b.z;
        double by = height / 2 - b.y * focal / b.z;
        int length = (int) Math.ceil(Math.min(10000, Math.hypot(bx - ax, by - ay)));
        context.getMatrices().pushMatrix();
        context.getMatrices().translate((float) ax, (float) ay);
        context.getMatrices().rotate((float) Math.atan2(by - ay, bx - ax));
        context.fill(0, -thickness / 2, length, thickness - thickness / 2, color);
        context.getMatrices().popMatrix();
    }
}
