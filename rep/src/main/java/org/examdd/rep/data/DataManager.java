package org.examdd.rep.data;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.examdd.rep.Rep;

import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DataManager implements Listener {

    private final Rep plugin;
    private Connection connection;
    private final Map<UUID, PlayerData> playerDataCache;

    public DataManager(Rep plugin) {
        this.plugin = plugin;
        this.playerDataCache = new ConcurrentHashMap<>();
        initializeDatabase();
        loadAllData();
    }

    private void initializeDatabase() {
        try {
            File dataFolder = plugin.getDataFolder();
            if (!dataFolder.exists()) {
                dataFolder.mkdirs();
            }

            String dbPath = new File(dataFolder, "economy.db").getAbsolutePath();
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbPath);

            String createTable = "CREATE TABLE IF NOT EXISTS player_data (" +
                    "uuid TEXT PRIMARY KEY," +
                    "name TEXT NOT NULL," +
                    "gems BIGINT DEFAULT 0)";

            try (Statement stmt = connection.createStatement()) {
                stmt.execute(createTable);
            }

            plugin.getLogger().info("데이터베이스 초기화 완료!");

        } catch (SQLException e) {
            plugin.getLogger().severe("데이터베이스 초기화 실패: " + e.getMessage());
        }
    }

    private void loadAllData() {
        try {
            String query = "SELECT * FROM player_data";
            try (Statement stmt = connection.createStatement();
                 ResultSet rs = stmt.executeQuery(query)) {

                while (rs.next()) {
                    UUID uuid = UUID.fromString(rs.getString("uuid"));
                    String name = rs.getString("name");
                    long gems = rs.getLong("gems");

                    PlayerData data = new PlayerData(uuid, name, gems);
                    playerDataCache.put(uuid, data);
                }
            }

            plugin.getLogger().info("플레이어 데이터 " + playerDataCache.size() + "개 로드 완료!");

        } catch (SQLException e) {
            plugin.getLogger().severe("데이터 로드 실패: " + e.getMessage());
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        if (!playerDataCache.containsKey(uuid)) {
            PlayerData data = new PlayerData(uuid, player.getName());
            playerDataCache.put(uuid, data);
            savePlayerData(data);
        } else {
            PlayerData data = playerDataCache.get(uuid);
            data.setPlayerName(player.getName());
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        PlayerData data = playerDataCache.get(uuid);
        if (data != null) {
            savePlayerData(data);
        }
    }

    public PlayerData getPlayerData(UUID uuid) {
        return playerDataCache.get(uuid);
    }

    public PlayerData getPlayerData(String playerName) {
        return playerDataCache.values().stream()
                .filter(data -> data.getPlayerName().equalsIgnoreCase(playerName))
                .findFirst()
                .orElse(null);
    }

    // 보석 관련 메서드
    public long getGems(UUID uuid) {
        PlayerData data = playerDataCache.get(uuid);
        return data != null ? data.getGems() : 0;
    }

    public void setGems(UUID uuid, long gems) {
        PlayerData data = playerDataCache.get(uuid);
        if (data != null) {
            data.setGems(gems);
            savePlayerData(data);
        }
    }

    public void addGems(UUID uuid, long amount) {
        PlayerData data = playerDataCache.get(uuid);
        if (data != null) {
            data.addGems(amount);
            savePlayerData(data);
        }
    }

    public boolean removeGems(UUID uuid, long amount) {
        PlayerData data = playerDataCache.get(uuid);
        if (data != null && data.removeGems(amount)) {
            savePlayerData(data);
            return true;
        }
        return false;
    }

    public boolean hasGems(UUID uuid, long amount) {
        PlayerData data = playerDataCache.get(uuid);
        return data != null && data.hasGems(amount);
    }

    public void savePlayerData(PlayerData data) {
        try {
            String query = "INSERT OR REPLACE INTO player_data (uuid, name, gems) VALUES (?, ?, ?)";
            try (PreparedStatement stmt = connection.prepareStatement(query)) {
                stmt.setString(1, data.getUuid().toString());
                stmt.setString(2, data.getPlayerName());
                stmt.setLong(3, data.getGems());
                stmt.executeUpdate();
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("플레이어 데이터 저장 실패: " + e.getMessage());
        }
    }

    public void saveAllData() {
        for (PlayerData data : playerDataCache.values()) {
            savePlayerData(data);
        }
        plugin.getLogger().info("모든 플레이어 데이터 저장 완료!");
    }

    public void closeConnection() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("데이터베이스 연결 종료 실패: " + e.getMessage());
        }
    }
}