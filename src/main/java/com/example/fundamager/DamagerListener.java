package com.example.fundamager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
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
import org.bukkit.persistence.PersistentDataType;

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

        // Слот меча — разрешаем свободно класть/забирать
        if (slot == DamagerManager.SLOT_SWORD) {
            return;
        }

        event.setCancelled(true);

        // Золотой самородок — забрать монеты
        if (slot == DamagerManager.SLOT_COIN) {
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

        // Бутылочки — забрать опыт
        for (int bSlot : DamagerManager.SLOT_BOTTLES) {
            if (slot == bSlot) {
                int exp = plugin.getDamagerManager().getStoredExp(block);
                if (exp > 0) {
                    player.giveExp(exp);
                    plugin.getDamagerManager().addExp(block, -exp);
                    player.sendMessage(Component.text("Получено " + exp + " опыта", NamedTextColor.GREEN));
                    plugin.getDamagerManager().openGui(player, block);
                } else {
                    player.sendMessage(Component.text("Нет накопленного опыта", NamedTextColor.YELLOW));
                }
                return;
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof DamagerHolder holder)) return;
        Block block = holder.getBlockLocation().getBlock();
        if (!plugin.getDamagerManager().isDamager(block)) return;

        ItemStack sword = event.getInventory().getItem(DamagerManager.SLOT_SWORD);
        plugin.getDamagerManager().saveSword(block, sword);
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        boolean killedByDamager = event.getEntity().getPersistentDataContainer().has(
                new NamespacedKey(plugin, DamagerTask.KEY_DAMAGER_KILL),
                PersistentDataType.BYTE);
        if (!killedByDamager) return;

        int coins = plugin.getConfig().getInt("coins-per-kill", 1000);
        int exp = plugin.getConfig().getInt("exp-per-kill", 10);

        Block damagerBlock = findNearbyDamager(event.getEntity().getLocation());
        if (damagerBlock != null) {
            plugin.getDamagerManager().addCoins(damagerBlock, coins);
            plugin.getDamagerManager().addExp(damagerBlock, exp);
        }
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
