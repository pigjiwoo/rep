package org.examdd.rep.managers;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.examdd.rep.Rep;

import java.util.UUID;

public class EconomyManager {

    private final Rep plugin;
    private Economy vaultEconomy;

    public EconomyManager(Rep plugin) {
        this.plugin = plugin;
        setupEconomy();
    }

    private boolean setupEconomy() {
        if (plugin.getServer().getPluginManager().getPlugin("Vault") == null) {
            plugin.getLogger().severe("Vault를 찾을 수 없습니다!");
            return false;
        }

        RegisteredServiceProvider<Economy> rsp = plugin.getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            plugin.getLogger().severe("Economy 제공자를 찾을 수 없습니다!");
            return false;
        }

        vaultEconomy = rsp.getProvider();
        plugin.getLogger().info("Vault Economy 연동 완료!");
        return vaultEconomy != null;
    }

    public Economy getVaultEconomy() {
        return vaultEconomy;
    }

    // 코인 관련 메서드 (Vault 사용)
    public double getCoins(UUID uuid) {
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        return vaultEconomy.getBalance(player);
    }

    public double getCoins(Player player) {
        return vaultEconomy.getBalance(player);
    }

    public void setCoins(UUID uuid, double amount) {
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        double current = vaultEconomy.getBalance(player);
        double difference = amount - current;

        if (difference > 0) {
            vaultEconomy.depositPlayer(player, difference);
        } else if (difference < 0) {
            vaultEconomy.withdrawPlayer(player, Math.abs(difference));
        }
    }

    public void addCoins(UUID uuid, double amount) {
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        vaultEconomy.depositPlayer(player, amount);
    }

    public boolean removeCoins(UUID uuid, double amount) {
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        if (vaultEconomy.has(player, amount)) {
            vaultEconomy.withdrawPlayer(player, amount);
            return true;
        }
        return false;
    }

    public boolean hasCoins(UUID uuid, double amount) {
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        return vaultEconomy.has(player, amount);
    }

    // 보석은 별도 데이터베이스로 관리
    public long getGems(UUID uuid) {
        return plugin.getDataManager().getGems(uuid);
    }

    public long getGems(Player player) {
        return getGems(player.getUniqueId());
    }

    public void setGems(UUID uuid, long amount) {
        plugin.getDataManager().setGems(uuid, amount);
    }

    public void addGems(UUID uuid, long amount) {
        plugin.getDataManager().addGems(uuid, amount);
    }

    public boolean removeGems(UUID uuid, long amount) {
        return plugin.getDataManager().removeGems(uuid, amount);
    }

    public boolean hasGems(UUID uuid, long amount) {
        return plugin.getDataManager().hasGems(uuid, amount);
    }

    // 송금 메서드 (Vault 사용)
    public boolean transferCoins(UUID from, UUID to, double amount) {
        if (amount <= 0) {
            return false;
        }

        OfflinePlayer fromPlayer = Bukkit.getOfflinePlayer(from);
        OfflinePlayer toPlayer = Bukkit.getOfflinePlayer(to);

        if (!vaultEconomy.has(fromPlayer, amount)) {
            return false;
        }

        vaultEconomy.withdrawPlayer(fromPlayer, amount);
        vaultEconomy.depositPlayer(toPlayer, amount);

        return true;
    }

    // 다이아 판매시 보석 지급
    public void sellDiamond(Player player, int diamondCount) {
        if (diamondCount <= 0) {
            return;
        }

        // 다이아 기본 가격 가져오기
        double diamondPrice = plugin.getConfigManager().getItemSellPrice(Material.DIAMOND);
        double totalCoins = diamondPrice * diamondCount;

        // 코인 지급 (Vault)
        vaultEconomy.depositPlayer(player, totalCoins);

        // 보석 지급 (설정에서 다이아당 보석 개수 가져오기)
        if (plugin.getConfig().getBoolean("diamond-to-gem.enabled", true)) {
            int gemsPerDiamond = plugin.getConfig().getInt("diamond-to-gem.gems-per-diamond", 10);
            long totalGems = gemsPerDiamond * diamondCount;
            addGems(player.getUniqueId(), totalGems);

            player.sendMessage("§a다이아 " + diamondCount + "개를 판매하여 §e" +
                    formatNumber(totalCoins) + " 코인§a과 §b" +
                    formatNumber(totalGems) + " 보석§a을 획득했습니다!");
        } else {
            player.sendMessage("§a다이아 " + diamondCount + "개를 판매하여 §e" +
                    formatNumber(totalCoins) + " 코인§a을 획득했습니다!");
        }
    }

    // 숫자 포맷팅
    public static String formatNumber(double number) {
        if (number >= 1_000_000_000) {
            return String.format("%.1fB", number / 1_000_000_000.0);
        } else if (number >= 1_000_000) {
            return String.format("%.1fM", number / 1_000_000.0);
        } else if (number >= 1_000) {
            return String.format("%.1fK", number / 1_000.0);
        }
        return String.format("%.0f", number);
    }
}