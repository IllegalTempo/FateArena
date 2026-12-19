package com.fatearena.core.effect.particle;

import com.fatearena.FateArenaPlugin;
import com.fatearena.core.effect.SkillEffect;
import com.fatearena.core.effect.TemporaryLight;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A vertical cross with flared tips and a stem that extends to the ground. */
public final class CrossGameParticle extends GameParticle {
    private static final int FRAME_INTERVAL_TICKS = 5;
    private static final int REVEAL_TICKS = 12;
    private static final int REVEAL_FRAME_INTERVAL_TICKS = 2;
    private static final double TIP_SPACING = 0.25;
    private static final double STEM_SPACING = 0.55;
    private static final int MAX_STEM_SAMPLES = 192;
    private static final double FILL_SPACING = 0.65;
    private static final double LIGHT_SPACING = 4;

    // Trace the right edge from the crown to the stem. The other edge mirrors it.
    private static final List<Point> EDGE = createEdge();
    private static final Point STEM = EDGE.getLast();

    private final double scale;
    private final double heightAboveImpact;
    private final int durationTicks;
    private final int lightFadeTicks;
    private final Particle.DustOptions core;
    private final Particle.DustTransition halo;
    private final List<Point> fill;

    public CrossGameParticle(double span, double heightAboveImpact, int durationTicks, int lightFadeTicks,
                             Particle.DustOptions core, Particle.DustTransition halo) {
        if (!Double.isFinite(span) || span <= 0 || !Double.isFinite(heightAboveImpact)
                || heightAboveImpact < span * -STEM.y() / 10 || durationTicks <= 0) {
            throw new IllegalArgumentException("The cross must have room for its stem and a positive duration");
        }
        this.scale = span / 10;
        this.heightAboveImpact = heightAboveImpact;
        this.durationTicks = durationTicks;
        this.lightFadeTicks = lightFadeTicks;
        this.core = core;
        this.halo = halo;
        this.fill = createFill(scale);
    }

    @Override
    protected void spawn(SkillEffect.SpawnContext context) {
        Location impact = context.location();
        Location center = impact.clone().add(0, heightAboveImpact, 0);
        double groundY = findGroundY(impact);
        double yaw = Math.toRadians(impact.getYaw());
        Vector right = new Vector(Math.cos(yaw), 0, Math.sin(yaw));

        double bottom = groundY - center.getY();
        double top = EDGE.getFirst().y() * scale;
        int revealTicks = Math.min(REVEAL_TICKS, durationTicks - 1);
        List<Location> lightPositions = crossLightPositions(center, right, groundY);
        class CrossAnimation extends BukkitRunnable {
            private final List<TemporaryLight> lights = new ArrayList<>();
            private int nextLight;
            private int age;

            private void render() {
                double visibleHeight = age >= revealTicks ? top : bottom + (top - bottom) * age / revealTicks;
                spawnFrame(center, right, bottom, visibleHeight);
                double visibleY = center.getY() + visibleHeight;
                while (nextLight < lightPositions.size() && lightPositions.get(nextLight).getY() <= visibleY) {
                    lights.add(TemporaryLight.place(lightPositions.get(nextLight++)));
                }
            }

            @Override
            public void run() {
                if (++age >= durationTicks) {
                    TemporaryLight.fadeOut(lights, lightFadeTicks);
                    cancel();
                } else if (age < revealTicks ? age % REVEAL_FRAME_INTERVAL_TICKS == 0
                        : (age - revealTicks) % FRAME_INTERVAL_TICKS == 0) {
                    render();
                }
            }
        }
        CrossAnimation animation = new CrossAnimation();
        animation.runTaskTimer(FateArenaPlugin.getInstance(), 1L, 1L);
        animation.render();
    }

    private double findGroundY(Location impact) {
        World world = impact.getWorld();
        Location start = impact.clone();
        start.setY(Math.min(impact.getY() + 0.1, world.getMaxHeight()));
        double depth = start.getY() - world.getMinHeight();
        if (depth <= 0) return impact.getY();

        RayTraceResult ground = world.rayTraceBlocks(start, new Vector(0, -1, 0), depth,
                FluidCollisionMode.NEVER, true);
        return ground == null ? impact.getY() : Math.min(impact.getY(), ground.getHitPosition().getY());
    }

    private void spawnFrame(Location center, Vector right, double stemBottom, double visibleHeight) {
        for (Point point : fill) {
            if (point.y() > visibleHeight) break;
            Location sample = center.clone().add(right.clone().multiply(point.x())).add(0, point.y(), 0);
            spawnFill(sample);
        }
        for (Point point : EDGE) {
            double y = point.y() * scale;
            if (y <= visibleHeight) spawnPair(center, right, point.x() * scale, y);
        }

        double stemTop = STEM.y() * scale;
        int steps = Math.min(MAX_STEM_SAMPLES, (int) Math.ceil((stemTop - stemBottom) / STEM_SPACING));
        for (int step = 0; step < steps; step++) {
            double y = stemBottom + (stemTop - stemBottom) * step / steps;
            if (y > visibleHeight) break;

            spawnPair(center, right, STEM.x() * scale, y);
            spawnFill(center.clone().add(0, y, 0));
            if (step % 6 == 0) spawnSpark(center.clone().add(0, y, 0));
        }
        if (visibleHeight >= 0) {
            spawnSpark(center);
            spawnSpark(center.clone().add(right.clone().multiply(4.7 * scale)));
            spawnSpark(center.clone().subtract(right.clone().multiply(4.7 * scale)));
        }
        if (visibleHeight >= 4.4 * scale) spawnSpark(center.clone().add(0, 4.4 * scale, 0));
    }

    private List<Location> crossLightPositions(Location center, Vector right, double groundY) {
        List<Location> positions = new ArrayList<>();
        Location bottom = center.clone();
        World world = center.getWorld();
        bottom.setY(Math.max(groundY + 0.5, world.getMinHeight()));
        Location top = center.clone();
        top.setY(Math.min(top.getY() + EDGE.getFirst().y() * scale, world.getMaxHeight() - 1));
        if (top.getY() >= bottom.getY()) addLightPositions(positions, bottom, top);

        if (center.getBlockY() >= world.getMinHeight() && center.getBlockY() < world.getMaxHeight()) {
            Vector arm = right.clone().multiply(5 * scale);
            addLightPositions(positions, center.clone().subtract(arm), center.clone().add(arm));
        }
        positions.sort(Comparator.comparingDouble(Location::getY));
        return positions;
    }

    private void addLightPositions(List<Location> positions, Location start, Location end) {
        Vector line = end.toVector().subtract(start.toVector());
        int steps = Math.max(1, (int) Math.ceil(line.length() / LIGHT_SPACING));
        for (int step = 0; step < steps; step++) {
            positions.add(start.clone().add(line.clone().multiply((double) step / steps)));
        }
        positions.add(end);
    }

    private void spawnPair(Location center, Vector right, double x, double y) {
        Location level = center.clone().add(0, y, 0);
        Vector offset = right.clone().multiply(x);
        spawnPoint(level.clone().add(offset));
        if (x != 0) spawnPoint(level.subtract(offset));
    }

    private void spawnPoint(Location point) {
        World world = point.getWorld();
        world.spawnParticle(Particle.DUST, point, 2, 0.045, 0.045, 0.065, 0, core, true);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 3, 0.14, 0.13, 0.14, 0, halo, true);
    }

    private void spawnFill(Location point) {
        point.getWorld().spawnParticle(Particle.DUST, point, 2, 0.12, 0.12, 0.15, 0, core, true);
    }

    private void spawnSpark(Location point) {
        point.getWorld().spawnParticle(Particle.END_ROD, point, 4, 0.12, 0.12, 0.12, 0.025, null, true);
    }

    private static List<Point> createEdge() {
        List<Point> points = new ArrayList<>();
        points.add(new Point(0, 4.65));
        lineTo(points, new Point(1.2, 3.85));
        curveTo(points, new Point(0.55, 3.55), new Point(0.4, 3.1), new Point(0.48, 2.2));
        curveTo(points, new Point(0.55, 1.0), new Point(1.3, 0.4), new Point(2.25, 0.4));
        curveTo(points, new Point(3.2, 0.4), new Point(3.55, 0.5), new Point(3.95, 1));
        lineTo(points, new Point(5, 0));
        lineTo(points, new Point(3.95, -1));
        curveTo(points, new Point(3.5, -0.55), new Point(3, -0.4), new Point(2.2, -0.4));
        curveTo(points, new Point(1.05, -0.4), new Point(0.36, -1.4), new Point(0.34, -2.65));
        return List.copyOf(points);
    }

    private static List<Point> createFill(double scale) {
        List<Point> fill = new ArrayList<>();
        double spacing = FILL_SPACING / scale;
        for (double y = STEM.y() + spacing / 2; y < EDGE.getFirst().y(); y += spacing) {
            List<Double> crossings = new ArrayList<>();
            for (int index = 1; index < EDGE.size(); index++) {
                Point start = EDGE.get(index - 1);
                Point end = EDGE.get(index);
                if ((start.y() > y) == (end.y() > y)) continue;

                double x = start.interpolate(end, (y - start.y()) / (end.y() - start.y())).x();
                crossings.add(-x);
                crossings.add(x);
            }
            crossings.sort(Double::compare);
            // Each pair bounds a filled interval, including rows that intersect both flared tips.
            for (int index = 0; index < crossings.size(); index += 2) {
                double start = crossings.get(index);
                double width = crossings.get(index + 1) - start;
                int samples = (int) Math.ceil(width / spacing);
                for (int sample = 0; sample < samples; sample++) {
                    double x = start + width * (sample + 0.5) / samples;
                    fill.add(new Point(x * scale, y * scale));
                }
            }
        }
        return List.copyOf(fill);
    }

    private static void lineTo(List<Point> points, Point end) {
        Point start = points.getLast();
        int steps = (int) Math.ceil(start.distanceTo(end) / TIP_SPACING);
        for (int step = 1; step <= steps; step++) {
            points.add(start.interpolate(end, (double) step / steps));
        }
    }

    private static void curveTo(List<Point> points, Point first, Point second, Point end) {
        Point start = points.getLast();
        double length = start.distanceTo(first) + first.distanceTo(second) + second.distanceTo(end);
        int steps = (int) Math.ceil(length / TIP_SPACING);
        for (int step = 1; step <= steps; step++) {
            double t = (double) step / steps;
            Point a = start.interpolate(first, t);
            Point b = first.interpolate(second, t);
            Point c = second.interpolate(end, t);
            points.add(a.interpolate(b, t).interpolate(b.interpolate(c, t), t));
        }
    }

    private record Point(double x, double y) {
        Point interpolate(Point end, double t) {
            return new Point(x + (end.x - x) * t, y + (end.y - y) * t);
        }

        double distanceTo(Point end) {
            return Math.hypot(end.x - x, end.y - y);
        }
    }
}
