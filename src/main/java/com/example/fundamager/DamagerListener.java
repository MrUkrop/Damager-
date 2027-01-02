package com.example.fundamager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public class DamagerListener implements Listener {

    private final FunDamagerPlugin plugin;

    public DamagerListener(FunDamagerPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        ItemStack item = event.getItemInHand();
        if (!plugin.getDamagerItem().isDamagerItem(item)) return;
        plugin.getDamagerManager().markAsDamager(event.getBlockPlaced());
        event.getPlayer().sendMessage(Component.text("Блок дамагер установлен!", NamedTextColor.GREEN));
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (!plugin.getDamagerManager().isDamager(block)) return;

        ItemStack sword = plugin.getDamagerManager().getStoredSword(block);
        if (sword != null) {
            block.getWorld().dropItemNaturally(block.getLocation(), sword);
        }

        plugin.getDamagerManager().unmarkDamager(block);
        event.setDropItems(false);
        block.getWorld().dropItemNaturally(block.getLocation(),
                plugin.getDamagerItem().createItem(0));
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null) return;
        if (!plugin.getDamagerManager().isDamager(block)) return;

        event.setCancelled(true);
        plugin.getDamagerManager().openGui(event.getPlayer(), block);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof DamagerHolder holder)) return;
        if (event.getClickedInventory() == null) return;
        if (!event.getClickedInventory().equals(event.getInventory())) return;

        if (!(event.getWhoClicked() instanceof Player player)) return;
        Block block = holder.getBlockLocation().getBlock();
        if (!plugin.getDamagerManager().isDamager(block)) return;

        int slot = event.getSlot();

        if (event.getClickedInventory().equals(event.getInventory())) {
            // Золотой самородок — забрать монеты
            if (slot == DamagerManager.SLOT_COIN) {
                event.setCancelled(true);
                int coins = plugin.getDamagerManager().takeCoins(block);
                if (coins > 0) {
                    plugin.getEconomy().depositPlayer(player, coins);
                    player.sendMessage(Component.text("Забрано " + coins + " монет", NamedTextColor.GREEN));
                    plugin.getDamagerManager().openGui(player, block);
                } else {
                    player.sendMessage(Component.text("Нет накопленных монет", NamedTextColor.YELLOW));
                }
                return;
            }

            // Слот меча — только для мечей
            if (slot == DamagerManager.SLOT_SWORD) {
                ItemStack cursor = event.getCursor();
                ItemStack current = event.getCurrentItem();

                boolean cursorSword = cursor != null && cursor.getType().toString().contains("SWORD");
                boolean currentSword = current != null && current.getType().toString().contains("SWORD");

                // Разрешаем, если в курсоре меч или в слоте уже меч (забираем)
                if (cursorSword || currentSword || (cursor == null && current == null)) {
                    event.setCancelled(false);
                } else {
                    event.setCancelled(true);
                }
                return;
            }

            // Слоты бутылочек — только для бутылочек
            for (int bSlot : DamagerManager.SLOT_BOTTLES) {
                if (slot == bSlot) {
                    ItemStack cursor = event.getCursor();
                    ItemStack current = event.getCurrentItem();

                    boolean cursorBottle = cursor != null &&
                            (cursor.getType() == Material.GLASS_BOTTLE || cursor.getType() == Material.EXPERIENCE_BOTTLE);
                    boolean currentBottle = current != null &&
                            (current.getType() == Material.GLASS_BOTTLE || current.getType() == Material.EXPERIENCE_BOTTLE);

                    // Разрешаем, если в курсоре бутылочка или в слоте уже бутылочка
                    if (cursorBottle || currentBottle || (cursor == null && current == null)) {
                        event.setCancelled(false);
                    } else {
                        event.setCancelled(true);
                    }
                    return;
                }
            }

            // Всё остальное (стекло, прочее) — запрет
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof DamagerHolder holder)) return;
        Block block = holder.getBlockLocation().getBlock();
        if (!plugin.getDamagerManager().isDamager(block)) return;

        plugin.getDamagerManager().saveBottles(block, event.getInventory());
        plugin.getDamagerManager().processBottles(event.getInventory(), block);

        ItemStack sword = event.getInventory().getItem(DamagerManager.SLOT_SWORD);
        plugin.getDamagerManager().saveSword(block, sword);

        plugin.getDamagerManager().saveBottles(block, event.getInventory());
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        boolean killedByDamager = event.getEntity().getPersistentDataContainer().has(
                new NamespacedKey(plugin, DamagerTask.KEY_DAMAGER_KILL),
                PersistentDataType.BYTE);
        if (!killedByDamager) return;

        Block damagerBlock = findNearbyDamager(event.getEntity().getLocation());
        if (damagerBlock == null) return;

        int coins = calculateCoins(event.getEntity().getType().name());
        plugin.getDamagerManager().addCoins(damagerBlock, coins);

        int exp = plugin.getConfig().getInt("exp-per-kill", 10);
        int remainingExp = exp;

        ItemStack sword = plugin.getDamagerManager().getStoredSword(damagerBlock);
        if (sword != null && !sword.getType().isAir()
                && sword.getEnchantmentLevel(Enchantment.MENDING) > 0) {
            remainingExp = repairSword(damagerBlock, sword, exp);
        }

        if (remainingExp > 0) {
            plugin.getDamagerManager().addExp(damagerBlock, remainingExp);
        }
    }

    private int calculateCoins(String mobName) {
        Plugin spawnerShop = Bukkit.getPluginManager().getPlugin("SpawnerShop");
        if (spawnerShop != null && spawnerShop.getConfig().contains("mob_kill_rewards." + mobName)) {
            String range = spawnerShop.getConfig().getString("mob_kill_rewards." + mobName);
            if (range != null) {
                if (range.contains("-")) {
                    String[] parts = range.split("-");
                    try {
                        int min = Integer.parseInt(parts[0].trim());
                        int max = Integer.parseInt(parts[1].trim());
                        return min + (int) (Math.random() * (max - min + 1));
                    } catch (NumberFormatException ignored) {
                    }
                } else {
                    try {
                        return Integer.parseInt(range.trim());
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return plugin.getConfig().getInt("coins-per-kill", 1000);
    }

    private int repairSword(Block block, ItemStack sword, int exp) {
        ItemMeta meta = sword.getItemMeta();
        if (!(meta instanceof Damageable damageable)) return exp;

        int currentDamage = damageable.getDamage();
        if (currentDamage <= 0) return exp;

        int expNeeded = (currentDamage + 1) / 2;
        int expUsed = Math.min(exp, expNeeded);
        int repairAmount = expUsed * 2;

        int newDamage = Math.max(0, currentDamage - repairAmount);
        damageable.setDamage(newDamage);
        sword.setItemMeta(meta);
        plugin.getDamagerManager().saveSword(block, sword);

        return exp - expUsed;
    }

    private Block findNearbyDamager(Location location) {
        for (int x = -3; x <= 3; x++) {
            for (int y = -3; y <= 3; y++) {
                for (int z = -3; z <= 3; z++) {
                    Block block = location.clone().add(x, y, z).getBlock();
                    if (plugin.getDamagerManager().isDamager(block)) {
                        return block;
                    }
                }
            }
        }
        return null;
    }
}
