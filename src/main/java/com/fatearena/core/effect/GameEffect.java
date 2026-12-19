package com.fatearena.core.effect;

/** A reusable effect definition executed by a SkillEffect. */
public abstract class GameEffect {
    protected abstract void spawn(SkillEffect.SpawnContext context);
}
