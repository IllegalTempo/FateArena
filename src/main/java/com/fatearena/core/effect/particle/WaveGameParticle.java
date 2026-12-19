package com.fatearena.core.effect.particle;

import com.fatearena.FateArenaPlugin;
import com.fatearena.core.effect.SkillEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Objects;

/** A horizontal particle ring that expands or contracts over time. */
public final class WaveGameParticle<T> extends GameParticle {
    private final double startRadius;
    private final double endRadius;
    private final int durationTicks;
    private final int points;
    private final Particle particle;
    private final double spread;
    private final T data;

    /**
     * The first ring appears immediately and reaches the opposite radius after durationTicks.
     * Pass true to expand from innerRadius or false to contract from outerRadius.
     */
    public WaveGameParticle(boolean outward, double innerRadius, double outerRadius,
                            int durationTicks, int points, Particle particle, double spread, T data) {
        if (!Double.isFinite(innerRadius) || innerRadius < 0
                || !Double.isFinite(outerRadius) || outerRadius <= innerRadius) {
            throw new IllegalArgumentException("Wave radii must be finite, with 0 <= innerRadius < outerRadius");
        }
        if (durationTicks <= 0 || points <= 0 || !Double.isFinite(spread) || spread < 0) {
            throw new IllegalArgumentException("Wave duration and points must be positive and spread must be finite and non-negative");
        }

        this.startRadius = outward ? innerRadius : outerRadius;
        this.endRadius = outward ? outerRadius : innerRadius;
        this.durationTicks = durationTicks;
        this.points = points;
        this.particle = Objects.requireNonNull(particle, "particle");
        this.spread = spread;
        this.data = data;
    }

    @Override
    protected void spawn(SkillEffect.SpawnContext context) {
        Location center = context.location();
        World world = center.getWorld();
        spawnFrame(world, center, startRadius);

        new BukkitRunnable() {
            private int elapsedTicks;

            @Override
            public void run() {
                elapsedTicks++;
                if (elapsedTicks == durationTicks) {
                    cancel();
                    spawnFrame(world, center, endRadius);
                    return;
                }

                double progress = (double) elapsedTicks / durationTicks;
                double radius = startRadius + (endRadius - startRadius) * progress;
                spawnFrame(world, center, radius);
            }
        }.runTaskTimer(FateArenaPlugin.getInstance(), 1L, 1L);
    }

    private void spawnFrame(World world, Location center, double radius) {
        if (radius == 0) {
            world.spawnParticle(particle, center, 1, spread, spread, spread, 0, data);
            return;
        }

        for (int point = 0; point < points; point++) {
            double angle = point * Math.TAU / points;
            double x = center.getX() + radius * Math.cos(angle);
            double z = center.getZ() + radius * Math.sin(angle);
            world.spawnParticle(particle, x, center.getY(), z, 1, spread, spread, spread, 0, data);
        }
    }
}
