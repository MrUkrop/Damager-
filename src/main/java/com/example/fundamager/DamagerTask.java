package com.example.fundamager;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;

import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

public class DamagerTask extends BukkitRunnable {

    private final FunDamagerPlugin plugin;
    public static final String KEY_DAMAGER_KILL = "damager_kill";

    public DamagerTask(FunDamagerPlugin plugin) { this.plugin = plugin; }

    @Override
    public void run() {
        int radius = plugin.getConfig().getInt("attack-radius", 2);
        double baseDamage = plugin.getConfig().getDouble("base-damage", 2);

        Set<Location> toRemove = new HashSet<>();
        Iterator<Location> it = plugin.getDamagerManager().getActiveDamagers().iterator();

        while (it.hasNext()) {
            Location loc = it.next();
            Block block = loc.getBlock();

            if (!plugin.getDamagerManager().isDamager(block)) {
                toRemove.add(loc);
                continue;
            }

            attackNearby(block, radius, baseDamage);
        }

        for (Location loc : toRemove) {
            plugin.getDamagerManager().unmarkDamager(loc.getBlock());
        }
    }

    private void attackNearby(Block block, int radius, double baseDamage) {
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        BoundingBox box = BoundingBox.of(center, radius, radius, radius);
        Collection<Entity> entities = block.getWorld().getNearbyEntities(box);

        ItemStack sword = plugin.getDamagerManager().getStoredSword(block);
        double damage = baseDamage;
        boolean hasSword = sword != null && !sword.getType().isAir()
                && sword.getType().toString().contains("SWORD");

        if (hasSword) {
            damage = switch (sword.getType()) {
                case NETHERITE_SWORD -> 8;
                case DIAMOND_SWORD -> 7;
                case IRON_SWORD -> 6;
                case STONE_SWORD -> 5;
                case WOODEN_SWORD, GOLDEN_SWORD -> 4;
                default -> baseDamage;
            };

            int sharpness = sword.getEnchantmentLevel(Enchantment.SHARPNESS);
            if (sharpness > 0) {
                damage += 0.5 * (sharpness + 1);
            }
        }

        boolean damagedSword = false;

        for (Entity entity : entities) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living instanceof Player) continue;

            living.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, KEY_DAMAGER_KILL),
                    PersistentDataType.BYTE, (byte) 1);

            living.damage(damage);

            if (hasSword && !damagedSword) {
                damageSword(block, sword);
                damagedSword = true;
            }
        }
    }

    private void damageSword(Block block, ItemStack sword) {
        ItemMeta meta = sword.getItemMeta();
        if (!(meta instanceof Damageable damageable)) return;

        int unbreaking = sword.getEnchantmentLevel(Enchantment.UNBREAKING);
        if (unbreaking > 0 && Math.random() < 1.0 / (unbreaking + 1)) {
            return;
        }

        int maxDurability = sword.getType().getMaxDurability();
        int newDamage = damageable.getDamage() + 1;

        if (newDamage >= maxDurability) {
            plugin.getDamagerManager().saveSword(block, null);
        } else {
            damageable.setDamage(newDamage);
            sword.setItemMeta(meta);
            plugin.getDamagerManager().saveSword(block, sword);
        }
    }
}
