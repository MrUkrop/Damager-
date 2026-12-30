package com.example.fundamager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class DamagerItem {

    private final FunDamagerPlugin plugin;

    // Ключ ДОЛЖЕН совпадать с ключом в SpawnerShop
    public static final String NAMESPACE = "spawnershop";
    public static final String KEY = "item_type";
    public static final String VALUE = "DAMAGER";

    private final NamespacedKey typeKey;

    public DamagerItem(FunDamagerPlugin plugin) {
        this.plugin = plugin;
        this.typeKey = new NamespacedKey(NAMESPACE, KEY);
    }

    public NamespacedKey getTypeKey() { return typeKey; }

    public ItemStack createItem(int price) {
        ItemStack item = new ItemStack(Material.BARREL);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(Component.text("Блок дамагер", NamedTextColor.DARK_PURPLE)
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.BOLD, true));

        meta.lore(List.of(
                Component.text("Автоматически атакует мобов", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Собирает монеты и опыт", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.empty(),
                Component.text("Цена: " + price + " HowCoins", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("▶ Кликните чтобы купить", NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false)
        ));

        meta.setEnchantmentGlintOverride(true);

        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, VALUE);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isDamagerItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        String t = item.getItemMeta().getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
        return VALUE.equals(t);
    }
}
