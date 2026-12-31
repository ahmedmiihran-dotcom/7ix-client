package dev.sevenix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.particle.DustParticleEffect;

/** Cosmetic effects made from client-side particles, which are hidden by walls like any other particle. */
public final class Visuals {
    private static int age;

    private Visuals() {}

    public static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.isPaused()) return;
        age++;
        double x = client.player.getX();
        double y = client.player.getY();
        double z = client.player.getZ();

        Module particles = Modules.get("particles");
        if (particles.enabled) {
            for (int i = 0; i < Math.round(particles.value); i++) {
                dust(client, particles, x + Math.random() * 6 - 3, y + Math.random() * 2.5, z + Math.random() * 6 - 3);
            }
        }

        Module beams = Modules.get("lootbeams");
        if (beams.enabled && age % 5 == 0) {
            for (Entity entity : client.world.getEntities()) {
                if (!(entity instanceof ItemEntity) || !client.player.canSee(entity)) continue;
                for (double h = 0.4; h < 2.4; h += 0.25) {
                    dust(client, beams, entity.getX(), entity.getY() + h, entity.getZ());
                }
            }
        }

        if (age % 4 != 0) return;
        Module items = Modules.get("itemhl");
        Module crystals = Modules.get("crystalhl");
        Module projectiles = Modules.get("projectilehl");
        if (!items.enabled && !crystals.enabled && !projectiles.enabled) return;
        for (Entity entity : client.world.getEntities()) {
            Module match = entity instanceof ItemEntity ? items
                    : entity instanceof EndCrystalEntity ? crystals
                    : entity instanceof ProjectileEntity ? projectiles : null;
            // Only things in plain view: nothing is marked through walls.
            if (match == null || !match.enabled || !client.player.canSee(entity)) continue;
            dust(client, match, entity.getX(), entity.getY() + entity.getHeight() + 0.2, entity.getZ());
        }
    }

    private static void ring(MinecraftClient client, Module m, double x, double y, double z, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            dust(client, m, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius);
        }
    }

    private static void dust(MinecraftClient client, Module m, double x, double y, double z) {
        client.world.addParticleClient(new DustParticleEffect(m.color & 0xFFFFFF, 0.6f), x, y, z, 0, 0, 0);
    }
}
