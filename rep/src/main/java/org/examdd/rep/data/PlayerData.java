package org.examdd.rep.data;

import java.util.UUID;

public class PlayerData {

    private final UUID uuid;
    private String playerName;
    private long gems;

    public PlayerData(UUID uuid, String playerName) {
        this.uuid = uuid;
        this.playerName = playerName;
        this.gems = 0;
    }

    public PlayerData(UUID uuid, String playerName, long gems) {
        this.uuid = uuid;
        this.playerName = playerName;
        this.gems = gems;
    }

    // Getter 메서드
    public UUID getUuid() {
        return uuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    public long getGems() {
        return gems;
    }

    public void setGems(long gems) {
        this.gems = Math.max(0, gems);
    }

    public void addGems(long amount) {
        this.gems += amount;
        if (this.gems < 0) {
            this.gems = 0;
        }
    }

    public boolean removeGems(long amount) {
        if (this.gems >= amount) {
            this.gems -= amount;
            return true;
        }
        return false;
    }

    public boolean hasGems(long amount) {
        return this.gems >= amount;
    }
}