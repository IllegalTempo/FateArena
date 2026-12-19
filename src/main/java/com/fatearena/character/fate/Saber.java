package com.fatearena.character.fate;

import com.fatearena.FateArenaPlugin;
import com.fatearena.character.AttackInfo;
import com.fatearena.character.CharacterClass;
import com.fatearena.core.Managers.GameManager;
import com.fatearena.core.GameMob;
import com.fatearena.core.GamePlayer;
import com.fatearena.core.Projectile;
import com.fatearena.core.effect.SkillEffect;
import com.fatearena.core.effect.TemporaryLight;
import com.fatearena.core.effect.model.BlockDestructionEffect;
import com.fatearena.core.effect.model.Effect3D;
import com.fatearena.core.effect.particle.ConeGameParticle;
import com.fatearena.core.effect.particle.CrossGameParticle;
import com.fatearena.core.effect.particle.GroundFireflyGameParticle;
import com.fatearena.core.effect.particle.PillarGameParticle;
import com.fatearena.core.effect.particle.WaveGameParticle;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public class Saber extends CharacterClass {
    private static final String CHARACTER_NAME = "saber";

    public Saber(GamePlayer player) {
        super(CHARACTER_NAME, player);
    }

    private static final AttackInfo ATTACK_AUTO_A1 = new AttackInfo(10, "a1", 20, 7, 0);
    private static final AttackInfo ATTACK_AUTO_A2 = new AttackInfo(15, "a2", 25, 10, 0);
    private static final AttackInfo ATTACK_SKILL_1 = new AttackInfo(10, "s1", 40, 20, 20);
    private static final AttackInfo ATTACK_SKILL_2 = new AttackInfo(40, "s2", 40, 20, 20);

    private static final String SKILL_1_PROJECTILE_ANIMATION = "fatearena:saber_effect/s1_projectile_during";
    private static final int SKILL_1_PROJECTILE_ANIMATION_TICKS = 41;
    private static final double SKILL_1_HITBOX_PADDING = 1;
    private static final Projectile.HitDetection SKILL_1_HIT_DETECTION = (start, direction, distance, canHit) ->
            start.getWorld().rayTrace(start, direction, distance,
                    FluidCollisionMode.NEVER, true, SKILL_1_HITBOX_PADDING, canHit);
    private static final double SKILL_1_KNOCK_UP_SPEED = 0.65;
    private static final int SKILL_2_HIT_WINDOW_TICKS = 10;
    private static final double SKILL_2_HIT_RANGE = 2.0;
    private static final SkillEffect SKILL_2_HIT_EFFECT = new SkillEffect(
            new ConeGameParticle(12.0, 19.0 / 3.0, 80, 3, 5.0 / 3.0,
                    new Particle.DustOptions(Color.WHITE, 0.7f),
                    new Particle.DustOptions(Color.AQUA, 0.85f),
                    10, 0.1, 3, 0.1),
            new Effect3D(CHARACTER_NAME, "s2_onhit", 0, 24));

    private static final int ULT_CHARGE_TICKS = 120;
    private static final String ULT_CHARGING_SOUND = "fatearena:saber.ult_charging";
    private static final String ULT_RELEASE_SOUND = "fatearena:saber.ult_release";
    private static final int ULT_WAVE_START_FRAME = 20;
    private static final int ULT_WAVE_INTERVAL = 10;
    private static final int ULT_WAVE_DURATION = 14;
    private static final int ULT_WAVE_POINTS = 72;
    private static final double ULT_WAVE_RADIUS = 16;
    private static final double ULT_CHARGE_RADIUS = 8;
    private static final int ULT_ANIMATION_FRAMES = 160;
    private static final int ULT_FIRST_RECAST_TICK = 21;
    private static final int ULT_SWEEP_TICKS = 10;
    private static final int ULT_GROUND_FRAME_INTERVAL = 4;
    private static final int ULT_MIN_DAMAGE = 20;
    private static final int ULT_MAX_DAMAGE = 80;
    private static final double ULT_DOWNWARD_SPEED = 3.2;
    private static final int ULT_SLOWNESS_AMPLIFIER = 1;
    private static final int ULT_SLOWNESS_REFRESH_TICKS = 4;
    private static final double ULT_PILLAR_LENGTH = 20;
    private static final double ULT_PILLAR_WIDTH = 2;
    private static final double ULT_PILLAR_REACH = ULT_PILLAR_LENGTH + ULT_PILLAR_WIDTH;
    private static final double ULT_PILLAR_LIGHT_SPACING = 4;
    private static final int ULT_LIGHT_FADE_TICKS = 20;
    private static final double ULT_CROSS_HEIGHT = 30;
    private static final int ULT_CROSS_DURATION = 30;
    private static final double ULT_GROUND_PROBE_OFFSET = 1.25;
    private static final double ULT_GROUND_PARTICLE_OFFSET = 0.35;
    private static final PillarGameParticle ULT_PILLAR = new PillarGameParticle(
            ULT_PILLAR_LENGTH, ULT_PILLAR_WIDTH,
            new Particle.DustOptions(Color.fromRGB(255, 236, 148), 1.25f),
            new Particle.DustTransition(Color.fromRGB(255, 210, 45), Color.fromRGB(222, 123, 8), 1.8f));
    private static final SkillEffect ULT_PILLAR_EFFECT = new SkillEffect(ULT_PILLAR);
    private static final SkillEffect ULT_GROUNDED_PILLAR_EFFECT = new SkillEffect(
            ULT_PILLAR.withSamplePlacement(Saber::groundPillarSample));
    private static final SkillEffect ULT_CROSS = new SkillEffect(new CrossGameParticle(
            20, ULT_CROSS_HEIGHT, ULT_CROSS_DURATION, ULT_LIGHT_FADE_TICKS,
            new Particle.DustOptions(Color.fromRGB(255, 248, 191), 2.1f),
            new Particle.DustTransition(Color.fromRGB(255, 230, 93), Color.fromRGB(255, 174, 20), 2.9f)));
    private static final SkillEffect ULT_BLOCK_DESTRUCTION = new SkillEffect(new BlockDestructionEffect());
    private static final SkillEffect ULT_CHARGE_EFFECT = new SkillEffect(
            ULT_PILLAR, new GroundFireflyGameParticle(ULT_CHARGE_RADIUS, 7));
    private static final SkillEffect ULT_CHARGE_WAVE = new SkillEffect(
            new WaveGameParticle<>(false, 0.5, ULT_WAVE_RADIUS, ULT_WAVE_DURATION,
                    ULT_WAVE_POINTS, Particle.DUST, 0.08,
                    new Particle.DustOptions(Color.fromRGB(255, 210, 45), 1.2f)));

    private static final FateArenaPlugin plugin = FateArenaPlugin.getInstance();

    private int attackIndex = 0;
    private UltimateCast ultimateCast;
    private Runnable[] autoAttackSequence = new Runnable[]{
            this::Auto_A1,
            this::Auto_A2
    };

    @Override
    protected String getSkinTextureUrl() {
        // URL decoded from the supplied MineSkin texture value.
        return "http://textures.minecraft.net/texture/a8e8d9be86268e096729233f6bf521334e8543afbc61320b4456d53b69e83990";
    }

    @Override
    public void autoAttack() {
        if (!player.canAttack()) return;

        super.autoAttack();
        autoAttackSequence[attackIndex].run();
        attackIndex = (attackIndex + 1) % autoAttackSequence.length;

    }
    private boolean enoughMana(AttackInfo mana)
    {
        return mana.manaCost <= player.getMana();
    }
    @Override
    public void skill1()
    {
        if(!enoughMana(ATTACK_SKILL_1)) return;
        super.skill1();
        player.setCancelable(false);
        player.useMana(ATTACK_SKILL_1.manaCost);
        player.getAnimationManager().playAttackAnimation(ATTACK_SKILL_1);
        int combatRevision = player.getCombatRevision();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.canContinueAttack(combatRevision) || player.getChoosenCharacter() != this) return;

            new Projectile(1, player.getPlayer().getEyeLocation(), SKILL_1_PROJECTILE_ANIMATION,
                    SKILL_1_PROJECTILE_ANIMATION_TICKS, true,
                    Projectile.Movement.STRAIGHT, player, SKILL_1_HIT_DETECTION, ATTACK_SKILL_1.damage,
                    target -> skill1OnHit(target, combatRevision));

            player.setCancelable(true);
        }, ATTACK_SKILL_1.attackDelayTicks);
    }

    private void skill1OnHit(GameMob target, int combatRevision) {
        Entity entity = target.getEntity();
        if (!player.canContinueAttack(combatRevision) || target.getHealth() <= 0
                || !entity.isValid() || entity.isDead()) return;

        entity.setVelocity(entity.getVelocity().setY(SKILL_1_KNOCK_UP_SPEED));
    }

    @Override
    public void skill2() {
        if(!enoughMana(ATTACK_SKILL_2)) return;
        super.skill2();
        player.setCancelable(false);

        player.useMana(ATTACK_SKILL_2.manaCost);
        player.getAnimationManager().playAttackAnimation(ATTACK_SKILL_2);
        Vector backward = player.getPlayer().getLocation().getDirection()
                .setY(0)
                .normalize()
                .multiply(-1)
                .setY(0.1);
        player.getPlayer().setVelocity(backward);
        int combatRevision = player.getCombatRevision();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.canContinueAttack(combatRevision) || player.getChoosenCharacter() != this) return;

            Vector forward = player.getPlayer().getLocation().getDirection()
                    .setY(0)
                    .normalize()
                    .multiply(2)
                    .setY(0.1);
            player.getPlayer().setVelocity(forward);

            player.setCancelable(true);
            detectSkill2Hit(combatRevision);
        }, ATTACK_SKILL_2.attackDelayTicks);
    }

    private void detectSkill2Hit(int combatRevision) {
        new BukkitRunnable() {
            private int ticksRemaining = SKILL_2_HIT_WINDOW_TICKS;

            @Override
            public void run() {
                if (!player.canContinueAttack(combatRevision) || player.getChoosenCharacter() != Saber.this) {
                    cancel();
                    return;
                }
                GameMob target = findSkill2Target();
                if (target != null) {
                    cancel();
                    target.damage(ATTACK_SKILL_1.damage, Saber.this::Skill2_Onhit, player);
                    Vector backward = player.getPlayer().getLocation().getDirection()
                            .setY(0)
                            .normalize()
                            .multiply(-0.2)
                            .setY(0.1);
                    player.getPlayer().setVelocity(backward);
                } else if (--ticksRemaining == 0) {
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private GameMob findSkill2Target() {
        var caster = player.getPlayer();
        Location origin = caster.getLocation();
        double range = SKILL_2_HIT_RANGE;
        double nearestDistanceSquared = range * range;
        GameMob nearest = null;
        GameManager gameManager = plugin.getGameManager();
        for (Entity entity : caster.getNearbyEntities(range, range, range)) {
            GameMob target = gameManager.getGameMob(entity.getUniqueId());
            if (target == null || !player.canHit(target)) continue;

            double distanceSquared = origin.distanceSquared(entity.getLocation());
            if (distanceSquared <= nearestDistanceSquared) {
                nearestDistanceSquared = distanceSquared;
                nearest = target;
            }
        }
        return nearest;
    }

    private void Skill2_Onhit(GameMob hitTarget)
    {
        Location caster = player.getPlayer().getLocation().add(0, 1, 0);
        Location impact = hitTarget.getEntity().getLocation().add(0, 1, 0);
        SKILL_2_HIT_EFFECT.runEffect(skill2ConeOrigin(caster, impact), impact.setDirection(caster.getDirection()));
    }

    private Location skill2ConeOrigin(Location caster, Location impact) {
        Vector axis = impact.toVector().subtract(caster.toVector());
        if (axis.lengthSquared() < 1e-6) {
            axis = caster.getDirection();
        }
        axis.normalize();

        // Keep the cone's tip on Saber's side of the impact, even on point-blank hits.
        double tipOffset = Math.min(0.45, caster.distance(impact));
        return impact.clone().subtract(axis.clone().multiply(tipOffset)).setDirection(axis);
    }

    @Override
    public void ultimate() {
        if (ultimateCast != null) {
            if (ultimateCast.canContinue()) {
                ultimateCast.recast();
                return;
            }
            ultimateCast.finish();
        }
        if (!player.canAttack()) return;

        super.ultimate();
        player.setCancelable(false);
        player.getAnimationManager().playAttackAnimation("ult", ULT_ANIMATION_FRAMES, false);
        ultimateCast = new UltimateCast();
        var caster = player.getPlayer();
        caster.getWorld().playSound(caster.getLocation(), ULT_CHARGING_SOUND, SoundCategory.PLAYERS, 1f, 1f);
        ultimateCast.updateCasterEffects(0);
        ultimateCast.chargeFrame();
        ultimateCast.runTaskTimer(plugin, 1L, 1L);
    }

    private Location ultimatePillarPose(Location pivot, double offsetFromPivot, float pitch) {
        Location base = pivot.clone();
        base.setPitch(pitch);
        return base.add(base.getDirection().multiply(offsetFromPivot));
    }

    private static RayTraceResult tracePillarGround(Location point) {
        World world = point.getWorld();
        if (!world.isChunkLoaded(point.getBlockX() >> 4, point.getBlockZ() >> 4)) return null;

        Location start = point.clone();
        start.setY(Math.min(start.getY(), world.getMaxHeight()));
        double depth = start.getY() - world.getMinHeight();
        if (depth <= 0) return null;

        return world.rayTraceBlocks(start, new Vector(0, -1, 0), depth, FluidCollisionMode.NEVER, true);
    }

    private static Location groundPillarSample(Location point) {
        RayTraceResult ground = tracePillarGround(point);
        if (ground == null) return null;

        point.setY(ground.getHitPosition().getY() + ULT_GROUND_PARTICLE_OFFSET);
        return point;
    }

    private final class UltimateCast extends BukkitRunnable {
        private final int combatRevision = player.getCombatRevision();
        private final World world = player.getPlayer().getWorld();
        private final Set<UUID> hitTargets = new HashSet<>();
        private final TemporaryLight casterLight = new TemporaryLight();
        private final List<TemporaryLight> beamLights = new ArrayList<>();
        private int chargeTicks;
        private int releasedTicks;
        private Location releasePivot;
        private Location landedPillar;
        private double releasePillarOffset;
        private int damage;

        private boolean hasCaster() {
            var caster = player.getPlayer();
            return caster.isOnline() && caster.isValid() && !caster.isDead()
                    && caster.getWorld().equals(world) && player.getChoosenCharacter() == Saber.this;
        }

        private boolean canContinue() {
            return hasCaster() && player.canContinueAttack(combatRevision);
        }

        private void recast() {
            if (chargeTicks >= ULT_FIRST_RECAST_TICK && chargeTicks < ULT_CHARGE_TICKS) {
                release();
            }
        }

        @Override
        public void run() {
            if (!hasCaster() || (releasePivot == null && !player.canContinueAttack(combatRevision))) {
                finish();
                return;
            }
            if (releasePivot != null) {
                releasedTicks++;
                int frame = ULT_CHARGE_TICKS + releasedTicks;
                if (frame == ULT_ANIMATION_FRAMES) {
                    finish();
                    return;
                }
                if (player.canContinueAttack(combatRevision)) updateCasterEffects(frame);
                if (releasedTicks < ULT_SWEEP_TICKS) {
                    sweepFrame();
                } else if (releasedTicks == ULT_SWEEP_TICKS) {
                    landPillar();
                } else {
                    groundFrame();
                }
                return;
            }
            chargeTicks++;
            if (chargeTicks == ULT_CHARGE_TICKS) {
                release();
            } else {
                updateCasterEffects(chargeTicks);
                if (chargeTicks % 3 == 0) chargeFrame();
                if (chargeTicks >= ULT_WAVE_START_FRAME
                        && (chargeTicks - ULT_WAVE_START_FRAME) % ULT_WAVE_INTERVAL == 0) {
                    ULT_CHARGE_WAVE.runEffect(player.getPlayer().getLocation().add(0, 0.2, 0));
                }
            }
        }

        private void updateCasterEffects(int frame) {
            var caster = player.getPlayer();
            casterLight.moveTo(caster.getLocation().add(0, 1, 0));
            if (frame % ULT_SLOWNESS_REFRESH_TICKS != 0) return;

            // Short applications follow the actual cast length and expire if the cast ends early.
            int duration = Math.min(ULT_SLOWNESS_REFRESH_TICKS + 1, ULT_ANIMATION_FRAMES - frame);
            PotionEffect existing = caster.getPotionEffect(PotionEffectType.SLOWNESS);
            if (existing != null && (existing.getAmplifier() > ULT_SLOWNESS_AMPLIFIER
                    || (existing.getAmplifier() == ULT_SLOWNESS_AMPLIFIER
                    && (existing.isInfinite() || existing.getDuration() >= duration)))) return;

            caster.addPotionEffect(new PotionEffect(
                    PotionEffectType.SLOWNESS, duration, ULT_SLOWNESS_AMPLIFIER, false, false));
        }

        private void chargeFrame() {
            var caster = player.getPlayer();
            Location feet = caster.getLocation();
            Location pivot = feet.clone().add(0, 1, 0);
            ULT_CHARGE_EFFECT.runEffect(ultimatePillarPose(pivot, caster.getEyeHeight(), -90), feet);
        }

        private void release() {
            double charge = (double) (chargeTicks - ULT_FIRST_RECAST_TICK)
                    / (ULT_CHARGE_TICKS - ULT_FIRST_RECAST_TICK);
            damage = (int) Math.round(ULT_MIN_DAMAGE + (ULT_MAX_DAMAGE - ULT_MIN_DAMAGE) * charge);
            chargeTicks = ULT_CHARGE_TICKS;
            var caster = player.getPlayer();
            releasePivot = caster.getLocation().add(0, 1, 0);
            world.playSound(releasePivot, ULT_RELEASE_SOUND, SoundCategory.PLAYERS, 1f, 1f);
            releasePillarOffset = caster.getEyeHeight();
            Vector velocity = caster.getVelocity();
            caster.setVelocity(velocity.setY(Math.min(velocity.getY(), -ULT_DOWNWARD_SPEED)));
            player.getAnimationManager().playAttackAnimation(
                    "ult", ULT_ANIMATION_FRAMES, ULT_CHARGE_TICKS, false);
            updateCasterEffects(ULT_CHARGE_TICKS);
            sweepFrame();
        }

        private void sweepFrame() {
            Location pillar = sweepPose(releasedTicks);
            ULT_PILLAR_EFFECT.runEffect(pillar);

            // Check the midpoint too, where the tip travels more than its width between frames.
            Location midpoint = sweepPose(Math.max(0, releasedTicks - 0.5f));
            Predicate<BoundingBox> sweptVolume = hitbox -> ULT_PILLAR.intersects(pillar, hitbox)
                    || (releasedTicks > 0 && ULT_PILLAR.intersects(midpoint, hitbox));
            GameManager gameManager = plugin.getGameManager();
            for (Entity entity : world.getNearbyEntities(pillar, ULT_PILLAR_REACH, ULT_PILLAR_REACH, ULT_PILLAR_REACH)) {
                tryPillarHit(gameManager.getGameMob(entity.getUniqueId()), pillar.getYaw(), sweptVolume);
            }
        }

        private void landPillar() {
            landedPillar = sweepPose(ULT_SWEEP_TICKS);
            landedPillar.setY(player.getPlayer().getLocation().getY() + ULT_GROUND_PROBE_OFFSET);
            groundFrame();
            lightBeamPath(landedPillar);
            destroyBeamPath(landedPillar);
        }

        private void groundFrame() {
            int ticksOnGround = releasedTicks - ULT_SWEEP_TICKS;
            if (ticksOnGround % ULT_GROUND_FRAME_INTERVAL == 0) {
                ULT_GROUNDED_PILLAR_EFFECT.runEffect(landedPillar);
            }
            if (!player.canContinueAttack(combatRevision)) return;

            Location midpoint = ticksOnGround == 0 ? sweepPose(ULT_SWEEP_TICKS - 0.5f) : null;
            Predicate<BoundingBox> landingVolume = hitbox -> ULT_PILLAR.intersectsFootprint(landedPillar, hitbox)
                    || (midpoint != null && ULT_PILLAR.intersects(midpoint, hitbox));
            for (GameMob target : plugin.getGameManager().getGameMobs()) {
                tryPillarHit(target, landedPillar.getYaw(), landingVolume);
            }
        }

        private void tryPillarHit(GameMob target, float yaw, Predicate<BoundingBox> hitDetection) {
            if (target == null || target.getHealth() <= 0 || !player.canContinueAttack(combatRevision)
                    || !player.canHit(target)) return;

            Entity entity = target.getEntity();
            UUID id = entity.getUniqueId();
            if (entity.isDead() || hitTargets.contains(id) || !hitDetection.test(entity.getBoundingBox())) return;

            hitTargets.add(id);
            Location impact = entity.getLocation();
            impact.setYaw(yaw);
            target.damage(damage, hit -> ULT_CROSS.runEffect(impact), player);
        }

        private void lightBeamPath(Location base) {
            Vector direction = base.getDirection();
            for (double distance = 0; distance <= ULT_PILLAR_LENGTH; distance += ULT_PILLAR_LIGHT_SPACING) {
                Location point = base.clone().add(direction.clone().multiply(distance));
                RayTraceResult ground = tracePillarGround(point);
                if (ground == null) continue;

                point.setY(ground.getHitBlock().getY() + 1);
                beamLights.add(TemporaryLight.place(point));
            }
        }

        private void destroyBeamPath(Location base) {
            Vector direction = base.getDirection();
            Vector right = new Vector(direction.getZ(), 0, -direction.getX());
            Set<Block> surfaces = new HashSet<>();
            double edge = ULT_PILLAR_WIDTH / 2 - 0.25;
            double[] laneOffsets = {-edge, 0, edge};
            for (double distance = 0; distance <= ULT_PILLAR_LENGTH; distance += 0.5) {
                Location center = base.clone().add(direction.clone().multiply(distance));
                for (double offset : laneOffsets) {
                    Location point = center.clone().add(right.clone().multiply(offset));
                    RayTraceResult ground = tracePillarGround(point);
                    if (ground != null) surfaces.add(ground.getHitBlock());
                }
            }
            surfaces.forEach(block -> ULT_BLOCK_DESTRUCTION.runEffect(block.getLocation()));
        }

        private Location sweepPose(float frame) {
            float pitch = -90 + 90f * frame / ULT_SWEEP_TICKS;
            return ultimatePillarPose(releasePivot, releasePillarOffset, pitch);
        }

        private void finish() {
            cancel();
            casterLight.fadeOut(ULT_LIGHT_FADE_TICKS);
            TemporaryLight.fadeOut(beamLights, ULT_LIGHT_FADE_TICKS);
            ultimateCast = null;
        }
    }

    private void Auto_A1()
    {
        normalAutoAttack(ATTACK_AUTO_A1);
    }
    private void Auto_A2()
    {
        normalAutoAttack(ATTACK_AUTO_A2);


    }

}
