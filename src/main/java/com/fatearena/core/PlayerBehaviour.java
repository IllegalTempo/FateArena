package com.fatearena.core;

import com.fatearena.FateArenaPlugin;
import com.fatearena.core.Managers.GameManager;
import com.fatearena.otherinteractables.SelectCharacter;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;

public class PlayerBehaviour implements Listener {
    private final GameManager gameManager;

    public PlayerBehaviour(GameManager gameManager) {
        this.gameManager = gameManager;
    }

    private GamePlayer getPlayerWithCharacter(Player player) {
        GamePlayer gamePlayer = gameManager.getGamePlayer(player.getUniqueId());
        return gamePlayer != null && gamePlayer.canFight() && gamePlayer.getChoosenCharacter() != null
                ? gamePlayer : null;
    }

    @EventHandler
    public void onAttackSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        GamePlayer player = getPlayerWithCharacter(event.getPlayer());
        if (player == null) return;
        if (player.findFacingEntity() instanceof SelectCharacter) return;
        player.getChoosenCharacter().autoAttack();
    }

    @EventHandler
    public void onLeftClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.LEFT_CLICK_AIR && event.getAction() != Action.LEFT_CLICK_BLOCK) return;
        GamePlayer player = getPlayerWithCharacter(event.getPlayer());
        if (player == null) return;

        player.getChoosenCharacter().autoAttack();
        event.setCancelled(true);
    }

    @EventHandler
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        GamePlayer player = getPlayerWithCharacter(event.getPlayer());
        if (player == null) return;

        event.setCancelled(true);
        player.useSkill1();
    }

    @EventHandler
    public void onDropItem(PlayerDropItemEvent event) {
        GamePlayer player = getPlayerWithCharacter(event.getPlayer());
        if (player == null) return;

        event.setCancelled(true);
        int combatRevision = player.getCombatRevision();
        var character = player.getChoosenCharacter();
        // Let Spigot restore the dropped item before the skill replaces it with an animation item.
        Bukkit.getScheduler().runTask(FateArenaPlugin.getInstance(), () -> {
            if (player.canContinueAttack(combatRevision) && player.getChoosenCharacter() == character) {
                player.useSkill2();
            }
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHandItems(PlayerSwapHandItemsEvent event) {
        GamePlayer player = getPlayerWithCharacter(event.getPlayer());
        if (player == null) return;

        event.setCancelled(true);
        player.getChoosenCharacter().ultimate();
    }

    @EventHandler
    public void onRightClickEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (gameManager.getInteractableEntity(event.getRightClicked().getUniqueId()) instanceof SelectCharacter selector) {
            if (!event.isCancelled()) {
                GamePlayer player = gameManager.getGamePlayer(event.getPlayer().getUniqueId());
                if (player != null) selector.click(player);
                event.setCancelled(true);
            }
            return;
        }
        GamePlayer player = getPlayerWithCharacter(event.getPlayer());
        if (player == null) return;

        event.setCancelled(true);
        player.useSkill1();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerAttack(EntityDamageByEntityEvent event) {
        Entity source = event.getDamageSource().getCausingEntity();
        if (source == null) source = event.getDamager();
        if (!(source instanceof Player attacker)) return;

        GamePlayer player = gameManager.getGamePlayer(attacker.getUniqueId());
        if (player == null) return;

        Entity target = event.getEntity();
        if (gameManager.getInteractableEntity(target.getUniqueId()) instanceof SelectCharacter selector) {
            if (event.getDamager() == attacker) selector.click(player);
            event.setCancelled(true);
            return;
        }
        boolean checkTarget = player.getCurrentMatchStatus() != null || target instanceof Player;
        if (!player.canFight() || (checkTarget && !canHitEntity(player, target))) {
            event.setCancelled(true);
            return;
        }
        if (event.getDamager() != attacker || player.getChoosenCharacter() == null
                || player.getFacingEntity() == null) return;

        player.getChoosenCharacter().autoAttack();
        event.setCancelled(true);
    }

    private boolean canHitEntity(GamePlayer player, Entity entity) {
        GameMob target = gameManager.getGameMob(entity.getUniqueId());
        return target != null && player.canHit(target);
    }

    @EventHandler
    public void onPlayerInput(PlayerInputEvent event) {
        GamePlayer player = getPlayerWithCharacter(event.getPlayer());
        if (player == null) return;

        // Spigot fires this event before updating the player's current input.
        boolean shiftPressed = event.getInput().isSneak() && !event.getPlayer().getCurrentInput().isSneak();
        if (shiftPressed && (player.isCancelable() || player.canAttack())) {
            player.switchDefense();
        }

        if(isInputMoving(event))
        {
            player.getAnimationManager().isMoving = true;
        }
        else
        {
            player.getAnimationManager().isMoving = false;
        }
    }

    @EventHandler
    public void onPlayerSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking() && getPlayerWithCharacter(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }
    private boolean isInputMoving(PlayerInputEvent event) {
        return event.getInput().isForward() ^ event.getInput().isBackward() || event.getInput().isLeft() ^ event.getInput().isRight();
    }
}
