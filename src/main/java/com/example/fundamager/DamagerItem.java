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

    public static final String NAMESPACE = "spawnershop";
    public static final String KEY = "item_type";
    public static final String VALUE = "DAMAGER";

    private final NamespacedKey typeKey;

    public DamagerItem(FunDamagerPlugin plugin) {
        this.plugin = plugin;
        this.typeKey = new NamespacedKey(NAMESPACE, KEY);
    }

    public NamespacedKey getTypeKey() { return typeKey; }

    /**
     * Создаёт предмет «Блок дамагер» для выдачи игроку / дропа.
     * Описание — только характеристика, без цены и призыва к покупке.
     */
    public ItemStack createItem(int price) {
        ItemStack item = new ItemStack(Material.BARREL);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(Component.text("Блок дамагер", NamedTextColor.DARK_PURPLE)
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.BOLD, true));

        meta.lore(List.of(
                Component.text("Наносит урон радиусом 2 блока", NamedTextColor.GRAY)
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
