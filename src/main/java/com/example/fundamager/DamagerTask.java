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
        boolean hasSword = sword != null && !sword.getType().isAir()
                && sword.getType().toString().contains("SWORD");

        boolean damagedSword = false;

        for (Entity entity : entities) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living instanceof Player) continue;

            double damage = baseDamage;

            if (hasSword) {
                damage = calculateDamage(sword, living, baseDamage);
            }

            living.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, KEY_DAMAGER_KILL),
                    PersistentDataType.BYTE, (byte) 1);

            living.damage(damage);

            if (hasSword) {
                int fireAspect = sword.getEnchantmentLevel(Enchantment.FIRE_ASPECT);
                if (fireAspect > 0) {
                    living.setFireTicks(Math.max(living.getFireTicks(), fireAspect * 80));
                }

                int knockback = sword.getEnchantmentLevel(Enchantment.KNOCKBACK);
                if (knockback > 0) {
                    org.bukkit.util.Vector dir = living.getLocation().toVector()
                            .subtract(block.getLocation().toVector()).normalize();
                    living.setVelocity(living.getVelocity().add(dir.multiply(knockback * 0.5)));
                }
            }

            if (hasSword && !damagedSword) {
                damageSword(block, sword);
                damagedSword = true;
            }
        }
    }

    private double calculateDamage(ItemStack sword, LivingEntity target, double baseDamage) {
        double damage = switch (sword.getType()) {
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

        int smite = sword.getEnchantmentLevel(Enchantment.SMITE);
        if (smite > 0 && isUndead(target)) {
            damage += 2.5 * smite;
        }

        int bane = sword.getEnchantmentLevel(Enchantment.BANE_OF_ARTHROPODS);
        if (bane > 0 && isArthropod(target)) {
            damage += 2.5 * bane;
        }

        return damage;
    }

    private boolean isUndead(LivingEntity entity) {
        return switch (entity.getType()) {
            case ZOMBIE, ZOMBIE_VILLAGER, HUSK, DROWNED, SKELETON, STRAY, WITHER_SKELETON,
                 PHANTOM, ZOMBIFIED_PIGLIN, ZOGLIN, WITHER, SKELETON_HORSE, ZOMBIE_HORSE,
                 BOGGED, BREEZE -> true;
            default -> false;
        };
    }

    private boolean isArthropod(LivingEntity entity) {
        return switch (entity.getType()) {
            case SPIDER, CAVE_SPIDER, BEE, SILVERFISH, ENDERMITE -> true;
            default -> false;
        };
    }

    /**
     * Износ меча. Если есть Mending — прочность не тратится при атаке,
     * а ремонтируется от опыта в DamagerListener.onDeath().
     */
    private void damageSword(Block block, ItemStack sword) {
        if (sword.getEnchantmentLevel(Enchantment.MENDING) > 0) {
            return;
        }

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
            block.getWorld().playSound(block.getLocation(), org.bukkit.Sound.ENTITY_ITEM_BREAK, 1f, 1f);
        } else {
            damageable.setDamage(newDamage);
            sword.setItemMeta(meta);
            plugin.getDamagerManager().saveSword(block, sword);
        }
    }
}
