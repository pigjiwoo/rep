package org.examdd.rep.managers;

import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.examdd.rep.Rep;

import java.util.*;

public class CosmeticManager {

    private final Rep plugin;
    private final Map<String, CosmeticItem> cosmetics;

    public CosmeticManager(Rep plugin) {
        this.plugin = plugin;
        this.cosmetics = new HashMap<>();
        loadCosmetics();
    }

    private void loadCosmetics() {
        ConfigurationSection cosmeticSection = plugin.getConfig().getConfigurationSection("cosmetic-shop");
        if (cosmeticSection == null) return;

        loadCosmeticType("helmets", cosmeticSection, Material.NETHERITE_HELMET);
        loadCosmeticType("chestplates", cosmeticSection, Material.NETHERITE_CHESTPLATE);
        loadCosmeticType("leggings", cosmeticSection, Material.NETHERITE_LEGGINGS);
        loadCosmeticType("boots", cosmeticSection, Material.NETHERITE_BOOTS);

        plugin.getLogger().info("치장템 " + cosmetics.size() + "개 로드 완료!");
    }

    private void loadCosmeticType(String type, ConfigurationSection section, Material baseMaterial) {
        ConfigurationSection typeSection = section.getConfigurationSection(type);
        if (typeSection == null) return;

        for (String key : typeSection.getKeys(false)) {
            ConfigurationSection itemSection = typeSection.getConfigurationSection(key);
            if (itemSection == null) continue;

            String name = itemSection.getString("name");
            int price = itemSection.getInt("price");
            int customModelData = itemSection.getInt("custom-model-data");

            CosmeticItem item = new CosmeticItem(key, name, price, customModelData, baseMaterial, type);
            cosmetics.put(key, item);
        }
    }

    /**
     * 치장템 구매
     */
    public boolean buyCosmetic(Player player, String cosmeticId) {
        CosmeticItem cosmetic = cosmetics.get(cosmeticId);
        if (cosmetic == null) {
            player.sendMessage("§c존재하지 않는 치장템입니다!");
            return false;
        }

        // 보석 확인
        if (!plugin.getEconomyManager().hasGems(player.getUniqueId(), cosmetic.getPrice())) {
            player.sendMessage("§c보석이 부족합니다! 필요: §b" + cosmetic.getPrice() + " 보석");
            return false;
        }

        // 인벤토리 공간 확인
        if (player.getInventory().firstEmpty() == -1) {
            player.sendMessage("§c인벤토리 공간이 부족합니다!");
            return false;
        }

        // 보석 차감
        if (!plugin.getEconomyManager().removeGems(player.getUniqueId(), cosmetic.getPrice())) {
            player.sendMessage("§c구매 중 오류가 발생했습니다!");
            return false;
        }

        // 치장템 지급
        ItemStack item = createCosmeticItem(cosmetic);
        player.getInventory().addItem(item);

        player.sendMessage("§a" + cosmetic.getName() + "§a을(를) §b" +
                cosmetic.getPrice() + " 보석§a에 구매했습니다!");

        return true;
    }

    /**
     * 치장템 아이템 생성
     */
    private ItemStack createCosmeticItem(CosmeticItem cosmetic) {
        ItemStack item = new ItemStack(cosmetic.getBaseMaterial());
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName("§6" + cosmetic.getName());
            meta.setCustomModelData(cosmetic.getCustomModelData());

            List<String> lore = new ArrayList<>();
            lore.add("§7치장용 방어구");
            lore.add("§8능력치: 네더라이트 기준");
            lore.add("");
            lore.add("§e가격: §b" + cosmetic.getPrice() + " 보석");
            meta.setLore(lore);

            // 네더라이트 기준 스텟 적용
            applyArmorStats(meta, cosmetic.getType());

            // 플래그 숨기기
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.setUnbreakable(true);
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);

            item.setItemMeta(meta);
        }

        return item;
    }

    /**
     * 방어구 스텟 적용
     */
    private void applyArmorStats(ItemMeta meta, String type) {
        ConfigurationSection statsSection = plugin.getConfig().getConfigurationSection("cosmetic-stats." + type);
        if (statsSection == null) return;

        int armor = statsSection.getInt("armor", 0);
        int armorToughness = statsSection.getInt("armor-toughness", 0);

        EquipmentSlot slot = getSlotFromType(type);

        // 방어력
        if (armor > 0) {
            AttributeModifier armorModifier = new AttributeModifier(
                    UUID.randomUUID(),
                    "generic.armor",
                    armor,
                    AttributeModifier.Operation.ADD_NUMBER,
                    slot
            );
            meta.addAttributeModifier(Attribute.GENERIC_ARMOR, armorModifier);
        }

        // 방어 강도
        if (armorToughness > 0) {
            AttributeModifier toughnessModifier = new AttributeModifier(
                    UUID.randomUUID(),
                    "generic.armor_toughness",
                    armorToughness,
                    AttributeModifier.Operation.ADD_NUMBER,
                    slot
            );
            meta.addAttributeModifier(Attribute.GENERIC_ARMOR_TOUGHNESS, toughnessModifier);
        }
    }

    private EquipmentSlot getSlotFromType(String type) {
        return switch (type.toLowerCase()) {
            case "helmet", "helmets" -> EquipmentSlot.HEAD;
            case "chestplate", "chestplates" -> EquipmentSlot.CHEST;
            case "leggings" -> EquipmentSlot.LEGS;
            case "boots" -> EquipmentSlot.FEET;
            default -> EquipmentSlot.CHEST;
        };
    }

    public Map<String, CosmeticItem> getAllCosmetics() {
        return new HashMap<>(cosmetics);
    }

    public List<CosmeticItem> getCosmeticsByType(String type) {
        List<CosmeticItem> result = new ArrayList<>();
        for (CosmeticItem item : cosmetics.values()) {
            if (item.getType().equalsIgnoreCase(type)) {
                result.add(item);
            }
        }
        return result;
    }

    public CosmeticItem getCosmetic(String id) {
        return cosmetics.get(id);
    }

    // 치장템 정보 클래스
    public static class CosmeticItem {
        private final String id;
        private final String name;
        private final int price;
        private final int customModelData;
        private final Material baseMaterial;
        private final String type;

        public CosmeticItem(String id, String name, int price, int customModelData, Material baseMaterial, String type) {
            this.id = id;
            this.name = name;
            this.price = price;
            this.customModelData = customModelData;
            this.baseMaterial = baseMaterial;
            this.type = type;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public int getPrice() { return price; }
        public int getCustomModelData() { return customModelData; }
        public Material getBaseMaterial() { return baseMaterial; }
        public String getType() { return type; }
    }
}