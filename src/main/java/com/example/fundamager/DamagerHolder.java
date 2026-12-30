package com.example.fundamager;

import org.bukkit.Location;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class DamagerHolder implements InventoryHolder {
    private final Location blockLocation;
    private Inventory inventory;

    public DamagerHolder(Location blockLocation) { this.blockLocation = blockLocation; }
    public Location getBlockLocation() { return blockLocation; }
    @Override public Inventory getInventory() { return inventory; }
    public void setInventory(Inventory inventory) { this.inventory = inventory; }
}
