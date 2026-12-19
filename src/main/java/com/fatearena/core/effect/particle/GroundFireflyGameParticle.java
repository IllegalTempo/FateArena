package com.fatearena.core.effect.particle;

import com.fatearena.core.effect.SkillEffect;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/** Scatters fireflies and rising sparks across nearby ground surfaces. */
public final class GroundFireflyGameParticle extends GameParticle {
    private final double radius;
    private final int samples;

    public GroundFireflyGameParticle(double radius, int samples) {
        this.radius = radius;
        this.samples = samples;
    }

    @Override
    protected void spawn(SkillEffect.SpawnContext context) {
        Location center = context.location();
        World world = center.getWorld();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Vector down = new Vector(0, -1, 0);

        for (int sample = 0; sample < samples; sample++) {
            double angle = random.nextDouble(Math.TAU);
            double distance = radius * Math.sqrt(random.nextDouble());
            Location start = center.clone().add(distance * Math.cos(angle), 2, distance * Math.sin(angle));
            if (!world.isChunkLoaded(start.getBlockX() >> 4, start.getBlockZ() >> 4)) continue;

            RayTraceResult ground = world.rayTraceBlocks(start, down, 6, FluidCollisionMode.NEVER, true);
            if (ground == null) continue;

            Location point = ground.getHitPosition().toLocation(world).add(0, 0.12, 0);
            world.spawnParticle(Particle.FIREFLY, point, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.END_ROD, point, 0,
                    random.nextDouble(-0.2, 0.2), 1, random.nextDouble(-0.2, 0.2), 0.035);
        }
    }
}
