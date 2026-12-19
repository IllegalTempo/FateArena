package com.fatearena.core.Match;

import com.fatearena.core.GamePlayer;
import org.bukkit.ChatColor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Team {
    private static final ChatColor[] TEAM_COLORS = {
            ChatColor.RED, ChatColor.BLUE, ChatColor.GREEN, ChatColor.YELLOW,
            ChatColor.GOLD, ChatColor.LIGHT_PURPLE
    };
    private final int teamNumber;
    private final Map<GamePlayer, PlayerMatchStatus> players = new LinkedHashMap<>();

    public Team(int teamNumber, UUID matchId, GamePlayer[] players) {
        this.teamNumber = teamNumber;
        for (GamePlayer player : players) {
            PlayerMatchStatus status = new PlayerMatchStatus(this, matchId);
            this.players.put(player, status);
            player.joinMatch(status);
        }
    }

    public ChatColor getTeamColor() {
        return TEAM_COLORS[Math.floorMod(teamNumber, TEAM_COLORS.length)];
    }
    public int getTeamNumber() {
        return teamNumber;
    }

    public List<GamePlayer> getPlayers() {
        return List.copyOf(players.keySet());
    }

    public PlayerMatchStatus getPlayerStatus(GamePlayer player) {
        return players.get(player);
    }

    public int getAlivePlayerCount() {
        int count = 0;
        for (PlayerMatchStatus status : players.values()) {
            if (status.isAlive()) {
                count++;
            }
        }
        return count;
    }

    public boolean isAlive() {
        return getAlivePlayerCount() > 0;
    }
}
