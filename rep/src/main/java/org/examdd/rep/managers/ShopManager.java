package org.examdd.rep.managers;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.examdd.rep.Rep;

public class ShopManager {

    private final Rep plugin;

    public ShopManager(Rep plugin) {
        this.plugin = plugin;
    }

    /**
     * 플레이어가 아이템을 구매합니다
     */
    public boolean buyItem(Player player, Material material, int amount) {
        if (amount <= 0) {
            player.sendMessage("§c구매 수량은 1개 이상이어야 합니다!");
            return false;
        }

        double unitPrice = plugin.getConfigManager().getItemBuyPrice(material);
        double totalPrice = unitPrice * amount;

        // 돈 확인
        if (!plugin.getEconomyManager().hasCoins(player.getUniqueId(), totalPrice)) {
            player.sendMessage("§c코인이 부족합니다! 필요: §e" + EconomyManager.formatNumber(totalPrice) + " 코인");
            return false;
        }

        // 인벤토리 공간 확인
        if (!hasInventorySpace(player, material, amount)) {
            player.sendMessage("§c인벤토리 공간이 부족합니다!");
            return false;
        }

        // 돈 차감
        if (!plugin.getEconomyManager().removeCoins(player.getUniqueId(), totalPrice)) {
            player.sendMessage("§c구매 중 오류가 발생했습니다!");
            return false;
        }

        // 아이템 지급
        ItemStack item = new ItemStack(material, amount);
        player.getInventory().addItem(item);

        player.sendMessage("§a" + getItemDisplayName(material) + " §7x" + amount +
                "§a을(를) §e" + EconomyManager.formatNumber(totalPrice) + " 코인§a에 구매했습니다!");

        return true;
    }

    /**
     * 플레이어가 아이템을 판매합니다
     */
    public boolean sellItem(Player player, Material material, int amount) {
        if (amount <= 0) {
            player.sendMessage("§c판매 수량은 1개 이상이어야 합니다!");
            return false;
        }

        // 아이템 소지 확인
        if (!hasItem(player, material, amount)) {
            player.sendMessage("§c해당 아이템을 " + amount + "개 소지하고 있지 않습니다!");
            return false;
        }

        double unitPrice = plugin.getConfigManager().getItemSellPrice(material);
        double totalPrice = unitPrice * amount;

        // 아이템 제거
        removeItem(player, material, amount);

        // 돈 지급
        plugin.getEconomyManager().addCoins(player.getUniqueId(), totalPrice);

        // 다이아몬드인 경우 보석도 지급
        if (material == Material.DIAMOND) {
            if (plugin.getConfig().getBoolean("diamond-to-gem.enabled", true)) {
                int gemsPerDiamond = plugin.getConfig().getInt("diamond-to-gem.gems-per-diamond", 10);
                long totalGems = gemsPerDiamond * amount;
                plugin.getEconomyManager().addGems(player.getUniqueId(), totalGems);

                player.sendMessage("§a" + getItemDisplayName(material) + " §7x" + amount +
                        "§a을(를) §e" + EconomyManager.formatNumber(totalPrice) + " 코인§a과 §b" +
                        totalGems + " 보석§a에 판매했습니다!");
                return true;
            }
        }

        player.sendMessage("§a" + getItemDisplayName(material) + " §7x" + amount +
                "§a을(를) §e" + EconomyManager.formatNumber(totalPrice) + " 코인§a에 판매했습니다!");

        return true;
    }

    /**
     * 플레이어가 특정 아이템을 소지하고 있는지 확인
     */
    private boolean hasItem(Player player, Material material, int amount) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == material) {
                count += item.getAmount();
                if (count >= amount) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 플레이어 인벤토리에서 아이템 제거
     */
    private void removeItem(Player player, Material material, int amount) {
        int remaining = amount;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == material) {
                int itemAmount = item.getAmount();
                if (itemAmount <= remaining) {
                    remaining -= itemAmount;
                    item.setAmount(0);
                } else {
                    item.setAmount(itemAmount - remaining);
                    remaining = 0;
                }

                if (remaining <= 0) {
                    break;
                }
            }
        }
        player.updateInventory();
    }

    /**
     * 인벤토리에 공간이 있는지 확인
     */
    private boolean hasInventorySpace(Player player, Material material, int amount) {
        int maxStackSize = material.getMaxStackSize();
        int slotsNeeded = (int) Math.ceil((double) amount / maxStackSize);
        int emptySlots = 0;

        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null || item.getType() == Material.AIR) {
                emptySlots++;
            } else if (item.getType() == material && item.getAmount() < maxStackSize) {
                int space = maxStackSize - item.getAmount();
                amount -= space;
                if (amount <= 0) {
                    return true;
                }
            }
        }

        return emptySlots >= slotsNeeded;
    }

    /**
     * 아이템의 표시 이름 가져오기
     */
    private String getItemDisplayName(Material material) {
        String name = material.name().toLowerCase().replace("_", " ");
        String[] words = name.split(" ");
        StringBuilder result = new StringBuilder();

        for (String word : words) {
            if (word.length() > 0) {
                result.append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1))
                        .append(" ");
            }
        }

        return result.toString().trim();
    }
}