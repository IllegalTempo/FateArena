package com.fatearena.core.effect.model;

import com.fatearena.FateArenaPlugin;
import com.fatearena.core.effect.GameEffect;
import com.fatearena.core.effect.SkillEffect;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.level.ChunkPos;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Throws a copy of a block into the air and temporarily changes how clients see its surface. */
public final class BlockDestructionEffect extends GameEffect {
    private static final int RESTORE_TICKS = 100;
    private static final int REFRESH_TICKS = 10;
    private static final float FRAGMENT_SCALE = 0.8f;
    private static final float GRAVITY = 0.07f;
    private static final Material[] SCORCHED_MATERIALS = {
            Material.COAL_BLOCK, Material.OBSIDIAN, Material.BLACK_CONCRETE
    };
    private static final Map<Block, Destruction> ACTIVE = new HashMap<>();

    @Override
    protected void spawn(SkillEffect.SpawnContext context) {
        Location location = context.location();
        World world = location.getWorld();
        if (location.getBlockY() < world.getMinHeight() || location.getBlockY() >= world.getMaxHeight()
                || !world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) return;

        Block block = location.getBlock();
        if (!block.getType().isSolid()) return;

        Destruction active = ACTIVE.get(block);
        if (active != null) {
            active.launch();
            return;
        }

        Destruction destruction = new Destruction(block);
        ACTIVE.put(block, destruction);
        destruction.launch();
        destruction.runTaskTimer(FateArenaPlugin.getInstance(), 1L, 1L);
    }

    public static void clearAll() {
        ACTIVE.values().forEach(Destruction::close);
        ACTIVE.clear();
    }

    private static final class Destruction extends BukkitRunnable {
        private final Block block;
        private final Location origin;
        private BlockDisplay fragment;
        private final BlockData scorched;
        private float velocityX;
        private float velocityY;
        private float velocityZ;
        private int remainingTicks;
        private int fragmentAge;
        private int flightTicks;

        private Destruction(Block block) {
            this.block = block;
            origin = block.getLocation();
            ThreadLocalRandom random = ThreadLocalRandom.current();
            scorched = SCORCHED_MATERIALS[random.nextInt(SCORCHED_MATERIALS.length)].createBlockData();
        }

        private void launch() {
            removeFragment();
            fragmentAge = 0;
            remainingTicks = RESTORE_TICKS;

            ThreadLocalRandom random = ThreadLocalRandom.current();
            double heading = random.nextDouble(Math.TAU);
            double elevation = Math.toRadians(random.nextDouble(38, 78));
            double speed = random.nextDouble(0.85, 1.10);
            double horizontalSpeed = speed * Math.cos(elevation);
            velocityX = (float) (horizontalSpeed * Math.cos(heading));
            velocityY = (float) (speed * Math.sin(elevation));
            velocityZ = (float) (horizontalSpeed * Math.sin(heading));
            flightTicks = (int) Math.ceil(2 * velocityY / GRAVITY);
            BlockData original = block.getBlockData();
            Location launchPoint = origin.clone().add(0, 1, 0);
            fragment = block.getWorld().spawn(launchPoint, BlockDisplay.class, display -> {
                display.setBlock(original);
                display.setBrightness(new Display.Brightness(15, 15));
                display.setPersistent(false);
                display.setInterpolationDuration(1);
                display.setTransformation(fragmentPose(0));
            });
            sendAppearance(scorched, null);
        }

        private Transformation fragmentPose(int tick) {
            Quaternionf rotation = new Quaternionf().rotateXYZ(tick * 0.15f, tick * 0.18f, 0);
            float height = tick * (velocityY - GRAVITY * tick / 2);
            Vector3f translation = new Vector3f(-FRAGMENT_SCALE / 2).rotate(rotation)
                    .add(0.5f + velocityX * tick, FRAGMENT_SCALE / 2 + height, 0.5f + velocityZ * tick);
            return new Transformation(translation, rotation, new Vector3f(FRAGMENT_SCALE), new Quaternionf());
        }

        @Override
        public void run() {
            if (--remainingTicks == 0) {
                close();
                ACTIVE.remove(block);
                return;
            }
            if (fragment != null) {
                if (++fragmentAge == flightTicks || !fragment.isValid()) {
                    removeFragment();
                } else {
                    fragment.setTransformation(fragmentPose(fragmentAge));
                    fragment.setInterpolationDelay(0);
                }
            }
            if (remainingTicks % REFRESH_TICKS == 0) sendAppearance(scorched, null);
        }

        private void removeFragment() {
            if (fragment != null) {
                fragment.remove();
                fragment = null;
            }
        }

        private void sendAppearance(BlockData data, Packet<?> blockEntityUpdate) {
            ChunkPos chunk = new ChunkPos(block.getX() >> 4, block.getZ() >> 4);
            CraftWorld world = (CraftWorld) block.getWorld();
            var chunkMap = world.getHandle().getChunkSource().chunkMap;
            for (var viewer : chunkMap.getPlayers(chunk, false)) {
                viewer.getBukkitEntity().sendBlockChange(origin, data);
                if (blockEntityUpdate != null) viewer.connection.send(blockEntityUpdate);
            }
        }

        private void close() {
            cancel();
            removeFragment();
            if (block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                CraftWorld world = (CraftWorld) block.getWorld();
                var blockEntity = world.getHandle().getBlockEntity(new BlockPos(block.getX(), block.getY(), block.getZ()));
                sendAppearance(block.getBlockData(), blockEntity == null ? null : blockEntity.getUpdatePacket());
            }
        }
    }
}
