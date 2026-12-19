package com.fatearena.otherinteractables;

import com.fatearena.animation.AnimationClip;
import com.fatearena.character.CharacterClass;
import com.fatearena.core.GamePlayer;
import com.fatearena.core.InteractableEntity;
import org.bukkit.Location;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Objects;
import java.util.function.Function;
import java.util.stream.IntStream;

public final class SelectCharacter extends InteractableEntity {
    private static final int SPIN_TICKS = 20;
    private static final double SPIN_DEGREES = 720;
    // Start at t=2 so every step stays under 180 degrees for quaternion interpolation.
    private static final double SPIN_K = SPIN_DEGREES / IntStream.rangeClosed(2, SPIN_TICKS + 1)
            .mapToDouble(time -> 1.0 / time).sum();

    private final ItemDisplay display;
    private final ItemStack cardItem;
    private final ItemStack characterItem;
    private final Function<GamePlayer, ? extends CharacterClass> characterFactory;
    private boolean showingCharacter;
    private int queuedSpins;
    private int spinTick;
    private double spinDegrees;

    public SelectCharacter(Location location, String cardModelPath, String characterModelPath,
                           Function<GamePlayer, ? extends CharacterClass> characterFactory) {
        this(location, AnimationClip.createStaticItem(cardModelPath), AnimationClip.createStaticItem(characterModelPath),
                Objects.requireNonNull(characterFactory));
    }

    private SelectCharacter(Location location, ItemStack cardItem, ItemStack characterItem,
                            Function<GamePlayer, ? extends CharacterClass> characterFactory) {
        super(location.getWorld().spawn(location, Interaction.class, hitbox -> {
            hitbox.setInteractionWidth(1.4f);
            hitbox.setInteractionHeight(2.0f);
            hitbox.setPersistent(false);
        }));
        this.cardItem = cardItem;
        this.characterItem = characterItem;
        this.characterFactory = characterFactory;
        Location displayLocation = location.clone().add(0, 1, 0);
        displayLocation.setPitch(0);
        display = location.getWorld().spawn(displayLocation, ItemDisplay.class, itemDisplay -> {
            itemDisplay.setItemStack(cardItem);
            itemDisplay.setPersistent(false);
            itemDisplay.setInterpolationDuration(1);
        });
    }

    public void click(GamePlayer player) {
        CharacterClass character = characterFactory.apply(player);
        player.SelectCharacter(character);
        player.getPlayer().sendMessage("Selected " + character.getCharacterName() + ".");
        queuedSpins++;
    }

    public boolean tick() {
        if (!entity.isValid() || !display.isValid()) {
            cleanup();
            return false;
        }
        if (queuedSpins == 0) return true;

        spinTick++;
        spinDegrees += SPIN_K / (spinTick + 1);
        float angle = spinTick == SPIN_TICKS ? 0 : (float) Math.toRadians(spinDegrees);
        display.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotationY(angle),
                new Vector3f(1), new Quaternionf()));
        display.setInterpolationDelay(0);
        if (spinTick == SPIN_TICKS) {
            showingCharacter = !showingCharacter;
            display.setItemStack(showingCharacter ? characterItem : cardItem);
            queuedSpins--;
            spinTick = 0;
            spinDegrees = 0;
        }
        return true;
    }

    @Override
    public void cleanup() {
        display.remove();
        entity.remove();
    }
}
