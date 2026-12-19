package com.fatearena.core;

import org.bukkit.Location;

import java.util.function.Consumer;

public final class ParticleEffects {
    private ParticleEffects() {
    }

    static void spawnRing(Location center, double radius, int points, Consumer<Location> spawnParticle) {
        for (int point = 0; point < points; point++) {
            double angle = point * Math.TAU / points;
            spawnParticle.accept(center.clone().add(radius * Math.cos(angle), 0, radius * Math.sin(angle)));
        }
    }
}
