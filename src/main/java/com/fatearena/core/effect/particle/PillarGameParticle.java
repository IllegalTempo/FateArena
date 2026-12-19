package com.fatearena.core.effect.particle;

import com.fatearena.core.effect.SkillEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.joml.Intersectiond;
import org.joml.Vector3d;

import java.util.function.UnaryOperator;

/** A glowing dust pillar extending from the origin along its yaw and pitch. */
public final class PillarGameParticle extends GameParticle {
    private static final Vector3d WORLD_X = new Vector3d(1, 0, 0);
    private static final Vector3d WORLD_Y = new Vector3d(0, 1, 0);
    private static final Vector3d WORLD_Z = new Vector3d(0, 0, 1);

    private final double length;
    private final double halfWidth;
    private final Particle.DustOptions core;
    private final Particle.DustTransition halo;
    private final UnaryOperator<Location> placeSample;

    public PillarGameParticle(double length, double width, Particle.DustOptions core,
                              Particle.DustTransition halo) {
        this(length, width, core, halo, UnaryOperator.identity());
    }

    private PillarGameParticle(double length, double width, Particle.DustOptions core,
                               Particle.DustTransition halo, UnaryOperator<Location> placeSample) {
        this.length = length;
        this.halfWidth = width / 2;
        this.core = core;
        this.halo = halo;
        this.placeSample = placeSample;
    }

    /** Creates a pillar that maps each beam sample to its render position, skipping null results. */
    public PillarGameParticle withSamplePlacement(UnaryOperator<Location> placement) {
        return new PillarGameParticle(length, halfWidth * 2, core, halo, placement);
    }

    @Override
    protected void spawn(SkillEffect.SpawnContext context) {
        Location origin = context.location();
        World world = origin.getWorld();
        Vector axis = origin.getDirection();
        int steps = (int) Math.ceil(length);
        double spread = halfWidth * 0.4;

        for (int step = 0; step <= steps; step++) {
            double distance = length * step / steps;
            Location center = placeSample.apply(origin.clone().add(axis.clone().multiply(distance)));
            if (center == null) continue;

            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 10, spread, spread, spread, 0, halo);
            world.spawnParticle(Particle.DUST, center, 5, 0.16, 0.12, 0.16, 0, core);
            world.spawnParticle(Particle.END_ROD, center, 2, spread, spread, spread, 0.025);
            if (step % 2 == 0) {
                world.spawnParticle(Particle.WAX_ON, center, 2, spread, spread, spread, 0.015);
            }
        }
    }

    /** Tests an entity hitbox against the pillar's oriented volume. */
    public boolean intersects(Location origin, BoundingBox hitbox) {
        Vector3d axis = toJoml(origin.getDirection());
        Vector3d right = toJoml(rightAxis(origin));
        Vector3d up = axis.cross(right, new Vector3d());
        Vector3d center = new Vector3d(origin.getX(), origin.getY(), origin.getZ())
                .fma(length / 2, axis);
        return Intersectiond.testObOb(
                center, right, up, axis, new Vector3d(halfWidth, halfWidth, length / 2),
                toJoml(hitbox.getCenter()), WORLD_X, WORLD_Y, WORLD_Z,
                new Vector3d(hitbox.getWidthX() / 2, hitbox.getHeight() / 2, hitbox.getWidthZ() / 2));
    }

    /** Tests the horizontal footprint of a level pillar, regardless of the target's height. */
    public boolean intersectsFootprint(Location origin, BoundingBox hitbox) {
        Location flat = origin.clone();
        flat.setPitch(0);
        flat.setY(0);
        BoundingBox projected = new BoundingBox(
                hitbox.getMinX(), -1, hitbox.getMinZ(), hitbox.getMaxX(), 1, hitbox.getMaxZ());
        return intersects(flat, projected);
    }

    private static Vector rightAxis(Location origin) {
        double yaw = Math.toRadians(origin.getYaw());
        return new Vector(Math.cos(yaw), 0, Math.sin(yaw));
    }

    private static Vector3d toJoml(Vector vector) {
        return new Vector3d(vector.getX(), vector.getY(), vector.getZ());
    }
}
