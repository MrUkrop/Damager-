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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DamagerManager {

    private final FunDamagerPlugin plugin;

    public static final int SLOT_COIN = 13;
    public static final int SLOT_SWORD = 22;

    // Левые — пустые бутылочки
    public static final int[] SLOT_EMPTY_BOTTLES = {10, 11, 12};
    // Правые — бутылочки опыта
    public static final int[] SLOT_EXP_BOTTLES = {14, 15, 16};
    // Объединённый список для сохранения/проверки кликов
    public static final int[] SLOT_BOTTLES = {10, 11, 12, 14, 15, 16};

    private static final String KEY_COINS = "stored_coins";
    private static final String KEY_EXP = "stored_exp";
    private static final String KEY_SWORD = "stored_sword";
    private static final String KEY_BOTTLES = "stored_bottles";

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

    public void saveBottles(Block block, Inventory inv) {
        BlockState state = block.getState();
        if (!(state instanceof Barrel barrel)) return;

        NamespacedKey key = new NamespacedKey(plugin, KEY_BOTTLES);
        byte[] data = serializeBottles(inv);
        if (data == null || data.length == 0) {
            barrel.getPersistentDataContainer().remove(key);
        } else {
            barrel.getPersistentDataContainer().set(key, PersistentDataType.BYTE_ARRAY, data);
        }
        barrel.update(true, false);
    }

    public void loadBottles(Block block, Inventory inv) {
        BlockState state = block.getState();
        if (!(state instanceof Barrel barrel)) return;

        NamespacedKey key = new NamespacedKey(plugin, KEY_BOTTLES);
        byte[] data = barrel.getPersistentDataContainer().get(key, PersistentDataType.BYTE_ARRAY);
        if (data == null) return;

        deserializeBottles(data, inv);
    }

    private byte[] serializeBottles(Inventory inv) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (int slot : SLOT_BOTTLES) {
                ItemStack item = inv.getItem(slot);
                if (item == null || item.getType().isAir()) {
                    out.write(0);
                } else {
                    out.write(1);
                    byte[] itemBytes = item.serializeAsBytes();
                    out.write(intToBytes(itemBytes.length));
                    out.write(itemBytes);
                }
            }
            return out.toByteArray();
        } catch (Exception e) {
            plugin.getLogger().warning("Ошибка сериализации бутылочек: " + e.getMessage());
            return null;
        }
    }

    private void deserializeBottles(byte[] data, Inventory inv) {
        try {
            ByteArrayInputStream in = new ByteArrayInputStream(data);
            for (int slot : SLOT_BOTTLES) {
                int flag = in.read();
                if (flag == -1 || flag == 0) continue;
                byte[] lenBytes = in.readNBytes(4);
                int len = bytesToInt(lenBytes);
                byte[] itemBytes = in.readNBytes(len);
                ItemStack item = ItemStack.deserializeBytes(itemBytes);
                inv.setItem(slot, item);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Ошибка десериализации бутылочек: " + e.getMessage());
        }
    }

    private byte[] intToBytes(int v) {
        return new byte[]{(byte) (v >>> 24), (byte) (v >>> 16), (byte) (v >>> 8), (byte) v};
    }

    private int bytesToInt(byte[] b) {
        return ((b[0] & 0xFF) << 24) | ((b[1] & 0xFF) << 16) | ((b[2] & 0xFF) << 8) | (b[3] & 0xFF);
    }

    /**
     * Заполняет пустые бутылочки опытом.
     * Левые слоты (10,11,12) — пустые GLASS_BOTTLE.
     * Правые слоты (14,15,16) — EXPERIENCE_BOTTLE (стакаются до 64).
     */
    public void processBottles(Inventory inv, Block block) {
        int exp = getStoredExp(block);
        int perBottle = plugin.getConfig().getInt("exp-per-bottle", 10);

        for (int emptySlot : SLOT_EMPTY_BOTTLES) {
            if (exp < perBottle) break;

            ItemStack item = inv.getItem(emptySlot);
            if (item == null || item.getType() != Material.GLASS_BOTTLE) continue;

            int amount = item.getAmount();

            // Уменьшаем стак пустых на 1
            if (amount <= 1) {
                inv.setItem(emptySlot, null);
            } else {
                item.setAmount(amount - 1);
                inv.setItem(emptySlot, item);
            }

            // Кладём 1 заполненную в правые слоты (стакаем)
            if (!addExperienceBottle(inv)) {
                // Нет места — возвращаем пустую обратно
                if (amount <= 1) {
                    inv.setItem(emptySlot, new ItemStack(Material.GLASS_BOTTLE, 1));
                } else {
                    item.setAmount(amount);
                    inv.setItem(emptySlot, item);
                }
                break;
            }

            exp -= perBottle;
        }

        BlockState state = block.getState();
        if (state instanceof Barrel barrel) {
            barrel.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, KEY_EXP), PersistentDataType.INTEGER, Math.max(0, exp));
            barrel.update(true, false);
        }
    }

    /**
     * Добавляет 1 EXPERIENCE_BOTTLE в правые слоты, стакая с существующими.
     * Возвращает false, если места нет.
     */
    private boolean addExperienceBottle(Inventory inv) {
        // Сначала пытаемся стакнуть с существующими
        for (int slot : SLOT_EXP_BOTTLES) {
            ItemStack item = inv.getItem(slot);
            if (item != null && item.getType() == Material.EXPERIENCE_BOTTLE) {
                if (item.getAmount() < 64) {
                    item.setAmount(item.getAmount() + 1);
                    inv.setItem(slot, item);
                    return true;
                }
            }
        }
        // Затем ищем пустой слот
        for (int slot : SLOT_EXP_BOTTLES) {
            ItemStack item = inv.getItem(slot);
            if (item == null || item.getType().isAir()) {
                inv.setItem(slot, new ItemStack(Material.EXPERIENCE_BOTTLE, 1));
                return true;
            }
        }
        return false;
    }

    public void openGui(Player player, Block block) {
        DamagerHolder holder = new DamagerHolder(block.getLocation());
        Inventory inv = Bukkit.createInventory(holder, 27, Component.text("Блок дамагер"));
        holder.setInventory(inv);

        ItemStack glass = createGlass();

        for (int i = 0; i < 27; i++) {
            if (i == SLOT_COIN || i == SLOT_SWORD) continue;
            boolean isBottleSlot = false;
            for (int b : SLOT_BOTTLES) if (b == i) { isBottleSlot = true; break; }
            if (isBottleSlot) continue;
            inv.setItem(i, glass);
        }

        ItemStack sword = getStoredSword(block);
        if (sword != null) inv.setItem(SLOT_SWORD, sword);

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

        loadBottles(block, inv);
        processBottles(inv, block);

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
