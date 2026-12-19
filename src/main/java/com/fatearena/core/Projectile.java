package com.fatearena.core;

import com.fatearena.FateArenaPlugin;
import com.fatearena.animation.AnimationClip;
import com.fatearena.core.Managers.AnimationManager;
import com.fatearena.core.Managers.GameManager;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Level;

/** A single-hit combat projectile, updated on the server thread. */
public final class Projectile {
    private static final int LIFETIME_TICKS = 100;
    private static final Set<Projectile> activeProjectiles = new HashSet<>();

    @FunctionalInterface
    public interface Movement {
        Movement STRAIGHT = projectile -> projectile.getLocation().getDirection();

        /** Returns the direction for this tick. A zero vector pauses movement for the tick. */
        Vector direction(Projectile projectile);
    }

    @FunctionalInterface
    public interface HitDetection {
        HitDetection DEFAULT = (start, direction, distance, canHit) ->
                start.getWorld().rayTrace(start, direction, distance,
                        FluidCollisionMode.NEVER, true, 0, canHit);

        /** Returns the first impact along this tick's path, or null to keep flying. */
        RayTraceResult trace(Location start, Vector direction, double distance, Predicate<Entity> canHit);
    }

    private final ItemDisplay display;
    private final double speed;
    private final Movement movement;
    private final GameMob owner;
    private final int ownerCombatRevision;
    private final HitDetection hitDetection;
    private final int damage;
    private final Consumer<GameMob> onHit;
    private int ageTicks;
    private long animationEndTick;

    /**
     * Spawns a stick-backed projectile on the server thread. Speed is in blocks per tick.
     * Use a resource-pack item key for the animation and its exported duration in ticks.
     * Paths without a namespace use fatearena. Pass null for the path to display a plain stick.
     */
    public Projectile(double speed, Location spawnLocation, String animationPath, int durationTicks, boolean loop,
                      Movement movement, GameMob owner, HitDetection hitDetection, int damage) {
        this(speed, spawnLocation, animationPath, durationTicks, loop, movement, owner, hitDetection, damage, null);
    }

    /**
     * Spawns a projectile with an optional target callback. Damaging hits use the normal
     * combat damage callback. Zero-damage hits call it directly for eligible targets.
     */
    public Projectile(double speed, Location spawnLocation, String animationPath, int durationTicks, boolean loop,
                      Movement movement, GameMob owner, HitDetection hitDetection, int damage,
                      Consumer<GameMob> onHit) {
        if (!Double.isFinite(speed) || speed <= 0 || damage < 0) {
            throw new IllegalArgumentException("Speed must be finite and positive, and damage must be nonnegative");
        }
        this.speed = speed;
        this.movement = Objects.requireNonNull(movement, "movement");
        this.owner = Objects.requireNonNull(owner, "owner");
        this.ownerCombatRevision = owner instanceof GamePlayer player ? player.getCombatRevision() : 0;
        this.hitDetection = Objects.requireNonNull(hitDetection, "hitDetection");
        this.damage = damage;
        this.onHit = onHit;
        Location origin = spawnLocation.clone();
        origin.checkFinite();
        if (!owner.getEntity().getWorld().equals(origin.getWorld())) {
            throw new IllegalArgumentException("The projectile must spawn in its owner's world");
        }

        long gameTime = origin.getWorld().getGameTime();
        ItemStack initialItem;
        if (animationPath == null) {
            initialItem = new ItemStack(Material.STICK);
        } else {
            initialItem = createAnimationItem(animationPath, durationTicks, gameTime);
            animationEndTick = loop ? 0 : gameTime + durationTicks;
        }
        display = origin.getWorld().spawn(origin, ItemDisplay.class, entity -> {
            entity.setItemStack(initialItem);
            entity.setGravity(false);
            entity.setPersistent(false);
            entity.setTeleportDuration(1);
        });
        activeProjectiles.add(this);
    }

    public Location getLocation() {
        return display.getLocation();
    }

    public GameMob getOwner() {
        return owner;
    }

    public int getAgeTicks() {
        return ageTicks;
    }

    /** Starts an animation at frame 0. A non-looping animation returns to a plain stick when it ends. */
    public void playAnimation(String animationPath, int durationTicks, boolean loop) {
        if (!activeProjectiles.contains(this)) return;

        long gameTime = display.getWorld().getGameTime();
        display.setItemStack(createAnimationItem(animationPath, durationTicks, gameTime));
        animationEndTick = loop ? 0 : gameTime + durationTicks;
    }

    private static ItemStack createAnimationItem(String animationPath, int durationTicks, long gameTime) {
        if (durationTicks <= 0 || durationTicks > 0x1000000) {
            throw new IllegalArgumentException("Animation duration must be between 1 and 16777216 ticks");
        }
        String modelPath = animationPath.contains(":") ? animationPath : "fatearena:" + animationPath;
        int frameOffset = AnimationManager.animationFrameOffset(gameTime, durationTicks, 0);
        return AnimationClip.createAnimatedItem(modelPath, frameOffset);
    }

    public void remove() {
        if (activeProjectiles.remove(this)) {
            display.remove();
        }
    }

    public static void tick(GameManager gameManager) {
        // Movement and hit handlers can spawn or remove projectiles during a tick.
        for (Projectile projectile : activeProjectiles.toArray(Projectile[]::new)) {
            if (!activeProjectiles.contains(projectile)) continue;
            try {
                projectile.advance(gameManager);
            } catch (RuntimeException exception) {
                projectile.remove();
                FateArenaPlugin.getInstance().getLogger().log(Level.WARNING, "Could not update projectile", exception);
            }
        }
    }

    public static void clear() {
        for (Projectile projectile : activeProjectiles.toArray(Projectile[]::new)) {
            projectile.remove();
        }
    }

    private void advance(GameManager gameManager) {
        if (ageTicks >= LIFETIME_TICKS || !display.isValid() || !owner.isValid()
                || !owner.getEntity().getWorld().equals(display.getWorld())
                || (owner instanceof GamePlayer player && !player.canContinueAttack(ownerCombatRevision))) {
            remove();
            return;
        }

        if (animationEndTick != 0 && display.getWorld().getGameTime() >= animationEndTick) {
            display.setItemStack(new ItemStack(Material.STICK));
            animationEndTick = 0;
        }

        Location start = getLocation();
        Vector direction = movement.direction(this).clone();
        ageTicks++;
        double lengthSquared = direction.lengthSquared();
        if (!Double.isFinite(lengthSquared)) {
            throw new IllegalArgumentException("Projectile movement must return a finite direction");
        }
        if (lengthSquared == 0 || !activeProjectiles.contains(this)) return;

        direction.normalize();
        Location destination = start.clone().add(direction.clone().multiply(speed)).setDirection(direction);
        destination.checkFinite();
        RayTraceResult hit = hitDetection.trace(start, direction, speed,
                entity -> canHit(gameManager.getGameMob(entity.getUniqueId())));
        if (!activeProjectiles.contains(this)) return;
        if (hit != null) {
            Entity entity = hit.getHitEntity();
            GameMob target = entity == null ? null : gameManager.getGameMob(entity.getUniqueId());
            boolean eligibleTarget = canHit(target);
            remove();
            if (eligibleTarget) {
                if (damage > 0) {
                    target.damage(damage, onHit, owner);
                } else if (onHit != null) {
                    onHit.accept(target);
                }
            }
            return;
        }

        if (!display.teleport(destination)) {
            remove();
        }
    }

    private boolean canHit(GameMob target) {
        if (target == null || !target.isValid() || target.getEntity().isDead()
                || owner.getEntity().getUniqueId().equals(target.getEntity().getUniqueId())
                || !display.getWorld().equals(target.getEntity().getWorld())) return false;

        if (owner instanceof GamePlayer player) return player.canHit(target);
        return !(target instanceof GamePlayer player) || player.canFight();
    }
}
