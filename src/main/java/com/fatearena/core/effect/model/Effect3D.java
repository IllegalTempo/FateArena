package com.fatearena.core.effect.model;

import com.fatearena.FateArenaPlugin;
import com.fatearena.animation.AnimationClip;
import com.fatearena.core.effect.GameEffect;
import com.fatearena.core.effect.SkillEffect;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;

import static com.fatearena.core.Managers.AnimationManager.animationFrameOffset;

public final class Effect3D extends GameEffect {
    private final String characterName;
    private final String animationName;
    private final int startFrame;
    private final int durationTicks;

    public Effect3D(String characterName, String animationName, int startFrame, int durationTicks) {
        if (durationTicks <= 0 || durationTicks > 0x1000000) {
            throw new IllegalArgumentException("Duration must be between 1 and 16777216 ticks");
        }
        this.characterName = characterName;
        this.animationName = animationName;
        this.startFrame = startFrame;
        this.durationTicks = durationTicks;
    }

    @Override
    protected void spawn(SkillEffect.SpawnContext context) {
        Location location = context.location();
        int frameOffset = animationFrameOffset(location.getWorld().getGameTime(), durationTicks, startFrame);
        var item = new AnimationClip(animationName, characterName, frameOffset).getEffectItem();
        ItemDisplay display = location.getWorld().spawn(location, ItemDisplay.class,
                entity -> entity.setItemStack(item));
        FateArenaPlugin plugin = FateArenaPlugin.getInstance();
        plugin.getServer().getScheduler().runTaskLater(plugin, display::remove, durationTicks);
    }
}
