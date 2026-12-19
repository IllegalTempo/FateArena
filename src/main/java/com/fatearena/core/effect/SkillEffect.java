package com.fatearena.core.effect;

import org.bukkit.Location;

import java.util.Objects;

/** Spawns an ordered group of game effects on the server thread. */
public final class SkillEffect {
    private final GameEffect[] effects;

    public SkillEffect(GameEffect... effects) {
        this.effects = effects.clone();
        for (GameEffect effect : this.effects) {
            Objects.requireNonNull(effect, "effect");
        }
    }

    /** Pass a shared location or one location per effect, in declaration order. */
    public void runEffect(Location... locations) {
        if (locations.length != 1 && locations.length != effects.length) {
            throw new IllegalArgumentException("Provide one shared location or one location per effect");
        }
        for (Location location : locations) {
            location.checkFinite();
            if (location.getWorld() == null) {
                throw new IllegalArgumentException("Effect location must have a world");
            }
        }
        for (int index = 0; index < effects.length; index++) {
            Location location = locations[locations.length == 1 ? 0 : index];
            effects[index].spawn(new SpawnContext(location.clone()));
        }
    }

    /** Only SkillEffect can create a context for spawning an effect. */
    public static final class SpawnContext {
        private final Location location;

        private SpawnContext(Location location) {
            this.location = location;
        }

        public Location location() {
            return location;
        }
    }
}
