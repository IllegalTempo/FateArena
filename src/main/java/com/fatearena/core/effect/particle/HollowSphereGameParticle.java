package com.fatearena.core.effect.particle;

import com.fatearena.core.effect.SkillEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;

public final class HollowSphereGameParticle<T> extends GameParticle {
    private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

    private final double radius;
    private final int points;
    private final Particle particle;
    private final double spread;
    private final T data;

    public HollowSphereGameParticle(double radius, int points, Particle particle, double spread, T data) {
        this.radius = radius;
        this.points = points;
        this.particle = particle;
        this.spread = spread;
        this.data = data;
    }

    @Override
    protected void spawn(SkillEffect.SpawnContext context) {
        Location center = context.location();
        World world = center.getWorld();
        for (int point = 0; point < points; point++) {
            double height = 1 - 2 * (point + 0.5) / points;
            double ringRadius = radius * Math.sqrt(1 - height * height);
            double angle = point * GOLDEN_ANGLE;
            double x = center.getX() + ringRadius * Math.cos(angle);
            double y = center.getY() + radius * height;
            double z = center.getZ() + ringRadius * Math.sin(angle);
            world.spawnParticle(particle, x, y, z, 1, spread, spread, spread, 0, data);
        }
    }
}
