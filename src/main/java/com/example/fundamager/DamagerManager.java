package com.example.fundamager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DamagerManager {

    private final FunDamagerPlugin plugin;

    public static final int SLOT_COIN = 13;
    public static final int SLOT_SWORD = 22;
    public static final int[] SLOT_BOTTLES = {10, 11, 12, 14, 15, 16, 24};

    private static final String KEY_COINS = "stored_coins";
    private static final String KEY_EXP = "stored_exp";
    private static final String KEY_SWORD = "stored_sword";

    private final Set<Location> activeDamagers = new HashSet<>();

    public DamagerManager(FunDamagerPlugin plugin) { this.plugin = plugin; }

    public Set<Location> getActiveDamagers() { return activeDamagers; }

    public boolean isDamager(Block block) {
        if (block.getType() != Material.BARREL) return false;
        BlockState state = block.getState();
        if (!(state instanceof Barrel barrel)) return false;
        return DamagerItem.VALUE.equals(barrel.getPersistentDataContainer().get(
                plugin.getDamagerItem().getTypeKey(), PersistentDataType.STRING));
    }

    public void markAsDamager(Block block) {
        BlockState state = block.getState();
        if (state instanceof Barrel barrel) {
            barrel.getPersistentDataContainer().set(
                    plugin.getDamagerItem().getTypeKey(), PersistentDataType.STRING, DamagerItem.VALUE);
            barrel.update(true, false);
        }
        activeDamagers.add(block.getLocation());
    }

    public void unmarkDamager(Block block) {
        activeDamagers.remove(block.getLocation());
    }

    public int getStoredCoins(Block block) {
        BlockState state = block.getState();
        if (state instanceof Barrel barrel) {
            Integer val = barrel.getPersistentDataContainer().get(
                    new NamespacedKey(plugin, KEY_COINS), PersistentDataType.INTEGER);
            return val == null ? 0 : val;
        }
        return 0;
    }

    public void addCoins(Block block, int amount) {
        BlockState state = block.getState();
        if (state instanceof Barrel barrel) {
            int current = getStoredCoins(block);
            barrel.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, KEY_COINS), PersistentDataType.INTEGER,
                    Math.max(0, current + amount));
            barrel.update(true, false);
        }
    }

    public int takeCoins(Block block) {
        int amount = getStoredCoins(block);
        BlockState state = block.getState();
        if (state instanceof Barrel barrel) {
            barrel.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, KEY_COINS), PersistentDataType.INTEGER, 0);
            barrel.update(true, false);
        }
        return amount;
    }

    public int getStoredExp(Block block) {
        BlockState state = block.getState();
        if (state instanceof Barrel barrel) {
            Integer val = barrel.getPersistentDataContainer().get(
                    new NamespacedKey(plugin, KEY_EXP), PersistentDataType.INTEGER);
            return val == null ? 0 : val;
        }
        return 0;
    }

    public void addExp(Block block, int amount) {
        BlockState state = block.getState();
        if (state instanceof Barrel barrel) {
            int current = getStoredExp(block);
            barrel.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, KEY_EXP), PersistentDataType.INTEGER,
                    Math.max(0, current + amount));
            barrel.update(true, false);
        }
    }

    public void saveSword(Block block, ItemStack sword) {
        BlockState state = block.getState();
        if (state instanceof Barrel barrel) {
            NamespacedKey key = new NamespacedKey(plugin, KEY_SWORD);
            if (sword == null || sword.getType().isAir()) {
                barrel.getPersistentDataContainer().remove(key);
            } else {
                barrel.getPersistentDataContainer().set(
                        key,
                        PersistentDataType.BYTE_ARRAY,
                        sword.serializeAsBytes()
                );
            }
            barrel.update(true, false);
        }
    }

    public ItemStack getStoredSword(Block block) {
        BlockState state = block.getState();
        if (state instanceof Barrel barrel) {
            byte[] bytes = barrel.getPersistentDataContainer().get(
                    new NamespacedKey(plugin, KEY_SWORD),
                    PersistentDataType.BYTE_ARRAY
            );
            if (bytes == null) return null;
            try {
                return ItemStack.deserializeBytes(bytes);
            } catch (Exception e) {
                plugin.getLogger().warning("Не удалось десериализовать меч: " + e.getMessage());
                return null;
            }
        }
        return null;
    }

    public void processBottles(Inventory inv, Block block) {
        int exp = getStoredExp(block);
        int perBottle = plugin.getConfig().getInt("exp-per-bottle", 10);

        for (int slot : SLOT_BOTTLES) {
            if (exp < perBottle) break;
            ItemStack item = inv.getItem(slot);
            if (item != null && item.getType() == Material.GLASS_BOTTLE) {
                int amount = item.getAmount();
                inv.setItem(slot, new ItemStack(Material.EXPERIENCE_BOTTLE, amount));
                exp -= perBottle * amount;
            }
        }

        BlockState state = block.getState();
        if (state instanceof Barrel barrel) {
            barrel.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, KEY_EXP), PersistentDataType.INTEGER, Math.max(0, exp));
            barrel.update(true, false);
        }
    }

    public void openGui(Player player, Block block) {
        DamagerHolder holder = new DamagerHolder(block.getLocation());
        Inventory inv = Bukkit.createInventory(holder, 27, Component.text("Блок дамагер"));
        holder.setInventory(inv);

        ItemStack glass = createGlass();

        // Заполняем только разрешённые пустые слоты
        for (int i = 0; i < 27; i++) {
            if (i == SLOT_COIN || i == SLOT_SWORD) continue;
            boolean isBottleSlot = false;
            for (int b : SLOT_BOTTLES) if (b == i) { isBottleSlot = true; break; }
            if (isBottleSlot) continue;
            inv.setItem(i, glass);
        }

        // Меч
        ItemStack sword = getStoredSword(block);
        if (sword != null) inv.setItem(SLOT_SWORD, sword);
        else inv.setItem(SLOT_SWORD, null);

        // Монеты
        int coins = getStoredCoins(block);
        ItemStack coinItem = new ItemStack(Material.GOLD_NUGGET);
        ItemMeta coinMeta = coinItem.getItemMeta();
        coinMeta.displayName(Component.text("Забрать монеты", NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        coinMeta.lore(List.of(
                Component.text("Накоплено: " + coins + " монет", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("▶ Кликните чтобы забрать", NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false)
        ));
        coinItem.setItemMeta(coinMeta);
        inv.setItem(SLOT_COIN, coinItem);

        // Бутылочки — пустые слоты
        for (int slot : SLOT_BOTTLES) inv.setItem(slot, null);

        player.openInventory(inv);
    }

    private ItemStack createGlass() {
        ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = glass.getItemMeta();
        meta.displayName(Component.text(" ").decoration(TextDecoration.ITALIC, false));
        glass.setItemMeta(meta);
        return glass;
    }
}
