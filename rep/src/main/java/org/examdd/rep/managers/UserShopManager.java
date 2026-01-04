package org.examdd.rep.managers;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.examdd.rep.Rep;

import java.io.File;
import java.sql.*;
import java.util.*;

public class UserShopManager {

    private final Rep plugin;
    private Connection connection;

    public UserShopManager(Rep plugin) {
        this.plugin = plugin;
        initializeDatabase();
    }

    private void initializeDatabase() {
        try {
            File dataFolder = plugin.getDataFolder();
            if (!dataFolder.exists()) {
                dataFolder.mkdirs();
            }

            String dbPath = new File(dataFolder, "usershop.db").getAbsolutePath();
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbPath);

            String createTable = "CREATE TABLE IF NOT EXISTS user_shop (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "seller_uuid TEXT NOT NULL," +
                    "seller_name TEXT NOT NULL," +
                    "item_data BLOB NOT NULL," +
                    "price REAL NOT NULL," +
                    "created_at BIGINT NOT NULL)";

            try (Statement stmt = connection.createStatement()) {
                stmt.execute(createTable);
            }

            plugin.getLogger().info("유저 상점 데이터베이스 초기화 완료!");

        } catch (SQLException e) {
            plugin.getLogger().severe("유저 상점 데이터베이스 초기화 실패: " + e.getMessage());
        }
    }

    /**
     * 아이템 등록
     */
    public boolean registerItem(Player player, ItemStack item, double price) {
        if (item == null || item.getAmount() == 0) {
            player.sendMessage("§c등록할 아이템을 손에 들어주세요!");
            return false;
        }

        if (price <= 0) {
            player.sendMessage("§c가격은 0보다 커야 합니다!");
            return false;
        }

        // 최대 등록 수 확인
        int maxListings = plugin.getConfig().getInt("user-shop.max-listings-per-player", 10);
        int currentListings = getPlayerListingCount(player.getUniqueId());

        if (currentListings >= maxListings) {
            player.sendMessage("§c최대 등록 개수(" + maxListings + "개)를 초과했습니다!");
            return false;
        }

        try {
            String query = "INSERT INTO user_shop (seller_uuid, seller_name, item_data, price, created_at) VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement stmt = connection.prepareStatement(query)) {
                stmt.setString(1, player.getUniqueId().toString());
                stmt.setString(2, player.getName());
                stmt.setBytes(3, item.serializeAsBytes());
                stmt.setDouble(4, price);
                stmt.setLong(5, System.currentTimeMillis());
                stmt.executeUpdate();
            }

            // 플레이어 인벤토리에서 아이템 제거
            player.getInventory().removeItem(item);

            player.sendMessage("§a" + item.getType().name() + " §7x" + item.getAmount() +
                    "§a을(를) §e" + EconomyManager.formatNumber(price) + " 코인§a에 등록했습니다!");

            return true;

        } catch (SQLException e) {
            plugin.getLogger().severe("아이템 등록 실패: " + e.getMessage());
            player.sendMessage("§c아이템 등록 중 오류가 발생했습니다!");
            return false;
        }
    }

    /**
     * 아이템 구매
     */
    public boolean buyItem(Player buyer, int listingId) {
        try {
            String query = "SELECT * FROM user_shop WHERE id = ?";
            try (PreparedStatement stmt = connection.prepareStatement(query)) {
                stmt.setInt(1, listingId);
                ResultSet rs = stmt.executeQuery();

                if (!rs.next()) {
                    buyer.sendMessage("§c해당 상품을 찾을 수 없습니다!");
                    return false;
                }

                UUID sellerUuid = UUID.fromString(rs.getString("seller_uuid"));
                String sellerName = rs.getString("seller_name");
                byte[] itemData = rs.getBytes("item_data");
                double price = rs.getDouble("price");

                // 자기 자신의 상품 구매 방지
                if (sellerUuid.equals(buyer.getUniqueId())) {
                    buyer.sendMessage("§c자신의 상품은 구매할 수 없습니다!");
                    return false;
                }

                // 돈 확인
                if (!plugin.getEconomyManager().hasCoins(buyer.getUniqueId(), price)) {
                    buyer.sendMessage("§c코인이 부족합니다! 필요: §e" + EconomyManager.formatNumber(price) + " 코인");
                    return false;
                }

                // 아이템 역직렬화
                ItemStack item = ItemStack.deserializeBytes(itemData);

                // 인벤토리 공간 확인
                if (buyer.getInventory().firstEmpty() == -1) {
                    buyer.sendMessage("§c인벤토리 공간이 부족합니다!");
                    return false;
                }

                // 거래 처리
                plugin.getEconomyManager().removeCoins(buyer.getUniqueId(), price);
                plugin.getEconomyManager().addCoins(sellerUuid, price);

                buyer.getInventory().addItem(item);

                // 데이터베이스에서 제거
                String deleteQuery = "DELETE FROM user_shop WHERE id = ?";
                try (PreparedStatement deleteStmt = connection.prepareStatement(deleteQuery)) {
                    deleteStmt.setInt(1, listingId);
                    deleteStmt.executeUpdate();
                }

                buyer.sendMessage("§a" + item.getType().name() + " §7x" + item.getAmount() +
                        "§a을(를) §e" + EconomyManager.formatNumber(price) + " 코인§a에 구매했습니다!");

                // 판매자가 온라인이면 알림
                Player seller = Bukkit.getPlayer(sellerUuid);
                if (seller != null && seller.isOnline()) {
                    seller.sendMessage("§a" + buyer.getName() + "§7님이 당신의 §a" + item.getType().name() +
                            " §7x" + item.getAmount() + "§7을(를) 구매했습니다! (+§e" +
                            EconomyManager.formatNumber(price) + " 코인§7)");
                }

                return true;
            }

        } catch (SQLException e) {
            plugin.getLogger().severe("아이템 구매 실패: " + e.getMessage());
            buyer.sendMessage("§c구매 중 오류가 발생했습니다!");
            return false;
        }
    }

    /**
     * 모든 등록 아이템 가져오기
     */
    public List<ShopListing> getAllListings() {
        List<ShopListing> listings = new ArrayList<>();

        try {
            String query = "SELECT * FROM user_shop ORDER BY created_at ASC";
            try (Statement stmt = connection.createStatement();
                 ResultSet rs = stmt.executeQuery(query)) {

                while (rs.next()) {
                    int id = rs.getInt("id");
                    UUID sellerUuid = UUID.fromString(rs.getString("seller_uuid"));
                    String sellerName = rs.getString("seller_name");
                    byte[] itemData = rs.getBytes("item_data");
                    double price = rs.getDouble("price");
                    long createdAt = rs.getLong("created_at");

                    ItemStack item = ItemStack.deserializeBytes(itemData);
                    listings.add(new ShopListing(id, sellerUuid, sellerName, item, price, createdAt));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("상점 목록 로드 실패: " + e.getMessage());
        }

        return listings;
    }

    /**
     * 플레이어의 등록 개수 확인
     */
    private int getPlayerListingCount(UUID uuid) {
        try {
            String query = "SELECT COUNT(*) FROM user_shop WHERE seller_uuid = ?";
            try (PreparedStatement stmt = connection.prepareStatement(query)) {
                stmt.setString(1, uuid.toString());
                ResultSet rs = stmt.executeQuery();
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("등록 개수 확인 실패: " + e.getMessage());
        }
        return 0;
    }

    // 상점 등록 정보 클래스
    public static class ShopListing {
        private final int id;
        private final UUID sellerUuid;
        private final String sellerName;
        private final ItemStack item;
        private final double price;
        private final long createdAt;

        public ShopListing(int id, UUID sellerUuid, String sellerName, ItemStack item, double price, long createdAt) {
            this.id = id;
            this.sellerUuid = sellerUuid;
            this.sellerName = sellerName;
            this.item = item;
            this.price = price;
            this.createdAt = createdAt;
        }

        public int getId() { return id; }
        public UUID getSellerUuid() { return sellerUuid; }
        public String getSellerName() { return sellerName; }
        public ItemStack getItem() { return item; }
        public double getPrice() { return price; }
        public long getCreatedAt() { return createdAt; }
    }
}