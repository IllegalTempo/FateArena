package com.fatearena.core.effect;

import com.fatearena.FateArenaPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Light;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A movable light source whose block can be shared by overlapping effects. */
public final class TemporaryLight implements AutoCloseable {
    private static final int MAX_LEVEL = 15;
    private static final Map<Block, Placement> PLACEMENTS = new HashMap<>();
    private Source source;

    public static TemporaryLight place(Location location) {
        TemporaryLight light = new TemporaryLight();
        light.moveTo(location);
        return light;
    }

    public void moveTo(Location location) {
        World world = location.getWorld();
        if (world == null || location.getBlockY() < world.getMinHeight()
                || location.getBlockY() >= world.getMaxHeight()
                || !world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            close();
            return;
        }

        Block next = location.getBlock();
        if (source != null && next.equals(source.placement.block)) return;

        close();
        Placement placement = PLACEMENTS.get(next);
        if (placement == null) {
            if (!next.getType().isAir()) return;

            placement = new Placement(next);
            PLACEMENTS.put(next, placement);
        }
        source = new Source(placement);
        placement.sources.add(source);
        placement.update();
    }

    public void fadeOut(int durationTicks) {
        fadeOut(List.of(this), durationTicks);
    }

    /** Fades the current positions together and releases their handles for reuse. */
    public static void fadeOut(Collection<TemporaryLight> lights, int durationTicks) {
        if (durationTicks <= 0) {
            lights.forEach(TemporaryLight::close);
            return;
        }

        List<Source> fading = new ArrayList<>();
        for (TemporaryLight light : lights) {
            if (light.source == null) continue;

            fading.add(light.source);
            light.source = null;
        }
        if (fading.isEmpty()) return;

        new BukkitRunnable() {
            private int elapsed;
            private int level = MAX_LEVEL;

            @Override
            public void run() {
                int nextLevel = (int) Math.ceil(MAX_LEVEL * (1.0 - (double) ++elapsed / durationTicks));
                if (nextLevel == level) return;

                level = nextLevel;
                for (Source source : fading) {
                    source.setLevel(level);
                }
                if (level == 0) cancel();
            }
        }.runTaskTimer(FateArenaPlugin.getInstance(), 1L, 1L);
    }

    @Override
    public void close() {
        if (source == null) return;

        source.setLevel(0);
        source = null;
    }

    public static void clearAll() {
        PLACEMENTS.values().forEach(Placement::restore);
        PLACEMENTS.clear();
    }

    private static final class Source {
        private final Placement placement;
        private int level = MAX_LEVEL;

        private Source(Placement placement) {
            this.placement = placement;
        }

        private void setLevel(int level) {
            this.level = level;
            if (level == 0) placement.sources.remove(this);
            placement.update();
        }
    }

    private static final class Placement {
        private final Block block;
        private final BlockData previous;
        private final Set<Source> sources = new HashSet<>();
        private BlockData applied;
        private int level;

        private Placement(Block block) {
            this.block = block;
            this.previous = block.getBlockData();
            this.applied = previous;
        }

        private void update() {
            if (PLACEMENTS.get(block) != this) return;

            if (sources.isEmpty()) {
                restore();
                PLACEMENTS.remove(block);
                return;
            }

            int brightest = 0;
            for (Source source : sources) {
                brightest = Math.max(brightest, source.level);
            }
            if (brightest != level && block.getBlockData().equals(applied)) {
                Light light = (Light) Material.LIGHT.createBlockData();
                light.setLevel(brightest);
                block.setBlockData(light, false);
                applied = light;
                level = brightest;
            }
        }

        private void restore() {
            if (block.getBlockData().equals(applied)) {
                block.setBlockData(previous, false);
            }
        }
    }
}
