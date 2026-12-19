package com.fatearena.core.effect.particle;

import com.fatearena.core.effect.SkillEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

import java.util.Objects;

/** A cone of widening dust spirals, with optional drifting cloud particles. */
public final class ConeGameParticle extends GameParticle {
    private final double length;
    private final double radius;
    private final int steps;
    private final int strands;
    private final double turns;
    private final Particle.DustOptions primaryDust;
    private final Particle.DustOptions secondaryDust;
    private final int dustCount;
    private final double dustSpread;
    private final int cloudInterval;
    private final double cloudSpeed;

    /** The cloud interval is measured in cone steps. Zero disables clouds. */
    public ConeGameParticle(double length, double radius, int steps, int strands, double turns,
                            Particle.DustOptions primaryDust, Particle.DustOptions secondaryDust,
                            int dustCount, double dustSpread, int cloudInterval, double cloudSpeed) {
        if (!Double.isFinite(length) || length <= 0 || !Double.isFinite(radius) || radius <= 0) {
            throw new IllegalArgumentException("Cone length and radius must be finite and positive");
        }
        if (steps <= 0 || strands <= 0 || dustCount <= 0 || cloudInterval < 0
                || !Double.isFinite(turns) || !Double.isFinite(dustSpread) || dustSpread < 0
                || !Double.isFinite(cloudSpeed) || cloudSpeed < 0) {
            throw new IllegalArgumentException("Invalid cone particle settings");
        }
        this.length = length;
        this.radius = radius;
        this.steps = steps;
        this.strands = strands;
        this.turns = turns;
        this.primaryDust = Objects.requireNonNull(primaryDust, "primaryDust");
        this.secondaryDust = Objects.requireNonNull(secondaryDust, "secondaryDust");
        this.dustCount = dustCount;
        this.dustSpread = dustSpread;
        this.cloudInterval = cloudInterval;
        this.cloudSpeed = cloudSpeed;
    }

    @Override
    protected void spawn(SkillEffect.SpawnContext context) {
        Location origin = context.location();
        Vector direction = origin.getDirection();
        Vector reference = Math.abs(direction.getY()) > 0.95 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector right = reference.crossProduct(direction).normalize();
        Vector up = direction.getCrossProduct(right);
        World world = origin.getWorld();
        world.spawnParticle(Particle.DUST, origin, 1, 0, 0, 0, 0, primaryDust);

        for (int step = 0; step < steps; step++) {
            double progress = (step + 1.0) / steps;
            Location center = origin.clone().add(direction.clone().multiply(length * progress));
            double stepRadius = radius * progress;
            boolean spawnCloud = cloudInterval > 0 && (step + 1) % cloudInterval == 0;
            for (int strand = 0; strand < strands; strand++) {
                double angle = Math.TAU * (progress * turns + (double) strand / strands);
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);
                Vector radial = right.clone().multiply(cos).add(up.clone().multiply(sin));
                Location point = center.clone().add(radial.multiply(stepRadius));
                Particle.DustOptions dust = strand == 0 ? primaryDust : secondaryDust;
                world.spawnParticle(Particle.DUST, point, dustCount, 0, dustSpread, dustSpread, dustSpread, dust);
                if (spawnCloud) {
                    Vector drift = direction.clone().add(right.clone().multiply(-sin)).add(up.clone().multiply(cos));
                    world.spawnParticle(Particle.CLOUD, point, 0, drift.getX(), drift.getY(), drift.getZ(), cloudSpeed);
                }
            }
        }
    }
}
