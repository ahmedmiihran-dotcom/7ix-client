package dev.sevenix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

/**
 * Animated outline for the block under the crosshair: edges grow in from the corners,
 * pulse, and a ring sweeps up and down. Drawn on the HUD by projecting the block's corners.
 */
public final class BlockHighlight {
    private static final int[][] EDGES = {
        {0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
    private static BlockPos last;
    private static long changedAt;

    private BlockHighlight() {}

    static void render(DrawContext context, RenderTickCounter counter) {
        MinecraftClient client = MinecraftClient.getInstance();
        Module module = Modules.get("blockhl");
        if (!module.enabled || client.player == null || client.world == null || client.currentScreen != null
                || !client.options.getPerspective().isFirstPerson()
                || !(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            last = null;
            return;
        }
        BlockPos pos = hit.getBlockPos();
        long now = System.currentTimeMillis();
        if (!pos.equals(last)) {
            last = pos.toImmutable();
            changedAt = now;
        }
        VoxelShape shape = client.world.getBlockState(pos).getOutlineShape(client.world, pos);
        if (shape.isEmpty()) return;
        Box box = shape.getBoundingBox().offset(pos.getX(), pos.getY(), pos.getZ()).expand(0.002);

        float tickDelta = counter.getTickProgress(false);
        Vec3d eye = client.player.getCameraPosVec(tickDelta);
        double yaw = Math.toRadians(client.player.getYaw(tickDelta));
        double pitch = Math.toRadians(client.player.getPitch(tickDelta));
        Vec3d forward = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d up = new Vec3d(-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));

        float pixels = client.getWindow().getScaleFactor();
        double width = context.getScaledWindowWidth() * pixels;
        double height = context.getScaledWindowHeight() * pixels;
        double fov = Extras.worldFov > 0 ? Extras.worldFov : client.options.getFov().getValue();
        View view = new View(eye, right, up, forward, height / 2 / Math.tan(Math.toRadians(fov) / 2), width, height);

        float pulse = 0.65f + 0.35f * (float) Math.sin(now / 220.0);
        int color = (module.color & 0xFFFFFF) | Math.round(255 * pulse) << 24;
        float grow = Math.min(1f, (now - changedAt) / 220f);

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(1f / pixels, 1f / pixels);
        Vec3d[] c = new Vec3d[8];
        for (int i = 0; i < 8; i++) {
            c[i] = new Vec3d((i & 1) == 0 ? box.minX : box.maxX, (i & 4) == 0 ? box.minY : box.maxY,
                    (i & 2) == 0 ? box.minZ : box.maxZ);
        }
        for (int[] edge : EDGES) {
            Vec3d a = c[edge[0]];
            Vec3d b = c[edge[1]];
            // Each half grows from its own corner until they meet in the middle.
            line(context, view, a, a.lerp(b, grow * 0.5), color);
            line(context, view, b, b.lerp(a, grow * 0.5), color);
        }
        double sweep = box.minY + (box.maxY - box.minY) * (0.5 + 0.5 * Math.sin(now / 400.0));
        int faint = (module.color & 0xFFFFFF) | 0x70000000;
        Vec3d p0 = new Vec3d(box.minX, sweep, box.minZ);
        Vec3d p1 = new Vec3d(box.maxX, sweep, box.minZ);
        Vec3d p2 = new Vec3d(box.maxX, sweep, box.maxZ);
        Vec3d p3 = new Vec3d(box.minX, sweep, box.maxZ);
        line(context, view, p0, p1, faint);
        line(context, view, p1, p2, faint);
        line(context, view, p2, p3, faint);
        line(context, view, p3, p0, faint);
        context.getMatrices().popMatrix();
    }

    private record View(Vec3d eye, Vec3d right, Vec3d up, Vec3d forward, double focal, double width, double height) {
        Vec3d toCamera(Vec3d world) {
            Vec3d d = world.subtract(eye);
            return new Vec3d(d.dotProduct(right), d.dotProduct(up), d.dotProduct(forward));
        }
    }

    private static void line(DrawContext context, View view, Vec3d from, Vec3d to, int color) {
        Vec3d a = view.toCamera(from);
        Vec3d b = view.toCamera(to);
        double near = 0.05;
        if (a.z < near && b.z < near) return;
        // Cut off whatever is behind the camera.
        if (a.z < near) a = a.lerp(b, (near - a.z) / (b.z - a.z));
        if (b.z < near) b = b.lerp(a, (near - b.z) / (a.z - b.z));
        double ax = view.width / 2 + a.x * view.focal / a.z;
        double ay = view.height / 2 - a.y * view.focal / a.z;
        double bx = view.width / 2 + b.x * view.focal / b.z;
        double by = view.height / 2 - b.y * view.focal / b.z;
        int length = (int) Math.round(Math.min(10000, Math.hypot(bx - ax, by - ay)));
        context.getMatrices().pushMatrix();
        context.getMatrices().translate((float) ax, (float) ay);
        context.getMatrices().rotate((float) Math.atan2(by - ay, bx - ax));
        context.fill(0, -1, length, 1, color);
        context.getMatrices().popMatrix();
    }
}
