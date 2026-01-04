package org.examdd.rep.utils;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.examdd.rep.Rep;

import java.util.HashMap;
import java.util.Map;

public class ConfigManager {

    private final Rep plugin;
    private final Map<Material, Double> itemPrices;
    private double buyMultiplier;
    private double sellMultiplier;

    public ConfigManager(Rep plugin) {
        this.plugin = plugin;
        this.itemPrices = new HashMap<>();
        loadConfig();
    }

    public void loadConfig() {
        plugin.reloadConfig();

        // 가격 배율 로드
        buyMultiplier = plugin.getConfig().getDouble("item-shop.buy-multiplier", 1.5);
        sellMultiplier = plugin.getConfig().getDouble("item-shop.sell-multiplier", 1.0);

        // 기본 아이템 가격 로드
        ConfigurationSection pricesSection = plugin.getConfig().getConfigurationSection("item-shop.default-prices");
        if (pricesSection != null) {
            for (String key : pricesSection.getKeys(false)) {
                try {
                    Material material = Material.valueOf(key.toUpperCase());
                    double price = pricesSection.getDouble(key);
                    itemPrices.put(material, price);
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("잘못된 아이템 이름: " + key);
                }
            }
        }

        // 모든 블럭에 대한 기본 가격 설정 (설정파일에 없는 경우)
        setDefaultPricesForAllBlocks();

        plugin.getLogger().info("설정 파일 로드 완료! 총 " + itemPrices.size() + "개의 아이템 가격이 설정되었습니다.");
    }

    private void setDefaultPricesForAllBlocks() {
        for (Material material : Material.values()) {
            if (material.isBlock() && material.isItem() && !itemPrices.containsKey(material)) {
                // 블럭 타입에 따른 기본 가격 설정
                double defaultPrice = calculateDefaultPrice(material);
                itemPrices.put(material, defaultPrice);
            }
        }
    }

    private double calculateDefaultPrice(Material material) {
        String name = material.name().toLowerCase();

        // 광물 및 귀중품
        if (name.contains("diamond")) return 1000.0;
        if (name.contains("netherite")) return 2000.0;
        if (name.contains("emerald")) return 500.0;
        if (name.contains("gold")) return 150.0;
        if (name.contains("iron")) return 100.0;
        if (name.contains("lapis")) return 40.0;
        if (name.contains("redstone")) return 30.0;
        if (name.contains("coal")) return 20.0;
        if (name.contains("copper")) return 50.0;
        if (name.contains("quartz")) return 60.0;

        // 나무 관련
        if (name.contains("log")) return 50.0;
        if (name.contains("planks")) return 20.0;
        if (name.contains("leaves")) return 5.0;
        if (name.contains("sapling")) return 10.0;

        // 돌 관련
        if (name.contains("stone") && !name.contains("blackstone")) return 20.0;
        if (name.contains("cobblestone")) return 15.0;
        if (name.contains("deepslate")) return 25.0;
        if (name.contains("obsidian")) return 200.0;

        // 흙 관련
        if (name.contains("dirt")) return 10.0;
        if (name.contains("grass")) return 15.0;
        if (name.contains("sand")) return 10.0;
        if (name.contains("gravel")) return 10.0;
        if (name.contains("clay")) return 30.0;

        // 네더 관련
        if (name.contains("netherrack")) return 15.0;
        if (name.contains("soul")) return 20.0;
        if (name.contains("basalt")) return 25.0;
        if (name.contains("blackstone")) return 30.0;

        // 엔드 관련
        if (name.contains("end_stone")) return 40.0;
        if (name.contains("purpur")) return 50.0;

        // 양모 및 장식
        if (name.contains("wool")) return 30.0;
        if (name.contains("concrete")) return 25.0;
        if (name.contains("terracotta")) return 20.0;
        if (name.contains("glass")) return 15.0;

        // 기본값
        return 10.0;
    }

    public double getItemBuyPrice(Material material) {
        return itemPrices.getOrDefault(material, 10.0) * buyMultiplier;
    }

    public double getItemSellPrice(Material material) {
        return itemPrices.getOrDefault(material, 10.0) * sellMultiplier;
    }

    public Map<Material, Double> getAllItemPrices() {
        return new HashMap<>(itemPrices);
    }

    public double getBuyMultiplier() {
        return buyMultiplier;
    }

    public double getSellMultiplier() {
        return sellMultiplier;
    }
}