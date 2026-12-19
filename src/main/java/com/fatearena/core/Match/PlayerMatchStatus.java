package com.fatearena.core.Match;

import java.util.UUID;

public class PlayerMatchStatus {
    private boolean isAlive;
    private int damageDealt;
    private int damageTaken;
    private final Team team;
    private final UUID matchId;
    public PlayerMatchStatus(Team team, UUID matchId)
    {
        isAlive = true;
        damageDealt = 0;
        damageTaken = 0;
        this.team = team;
        this.matchId = matchId;
    }
    public boolean eliminate() {
        if (!isAlive) return false;
        isAlive = false;
        return true;
    }
    public UUID getMatchId() {
        return matchId;
    }
    public Team getTeam() {
        return team;
    }
    public boolean isAlive() {
        return isAlive;
    }
    public int getDamageDealt() {
        return damageDealt;
    }
    public int getDamageTaken() {
        return damageTaken;
    }
    public void addDamageDealt(int damage) {
        damageDealt += damage;
    }
    public void addDamageTaken(int damage) {
        damageTaken += damage;
    }
}
