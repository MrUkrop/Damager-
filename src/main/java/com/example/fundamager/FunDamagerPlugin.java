package com.example.fundamager;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

public class FunDamagerPlugin extends JavaPlugin {

    private static FunDamagerPlugin instance;
    private Economy economy;
    private DamagerItem damagerItem;
    private DamagerManager damagerManager;
    private DamagerTask damagerTask;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        if (!setupEconomy()) {
            getLogger().severe("Vault или экономика не найдены. Отключаюсь.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        damagerItem = new DamagerItem(this);
        damagerManager = new DamagerManager(this);

        loadActiveDamagers();

        getServer().getPluginManager().registerEvents(new DamagerListener(this), this);

        damagerTask = new DamagerTask(this);
        int interval = getConfig().getInt("attack-interval", 20);
        damagerTask.runTaskTimer(this, interval, interval);

        getLogger().info("FunDamager включён.");
    }

    private void loadActiveDamagers() {
        for (org.bukkit.World world : getServer().getWorlds()) {
            for (org.bukkit.Chunk chunk : world.getLoadedChunks()) {
                for (org.bukkit.block.BlockState state : chunk.getTileEntities()) {
                    if (state instanceof org.bukkit.block.Barrel barrel) {
                        String type = barrel.getPersistentDataContainer().get(
                                damagerItem.getTypeKey(),
                                org.bukkit.persistence.PersistentDataType.STRING);
                        if (DamagerItem.VALUE.equals(type)) {
                            damagerManager.markAsDamager(state.getBlock());
                        }
                    }
                }
            }
        }
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) return false;
        RegisteredServiceProvider<Economy> rsp =
                getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return false;
        economy = rsp.getProvider();
        return economy != null;
    }

    public static FunDamagerPlugin getInstance() { return instance; }
    public Economy getEconomy() { return economy; }
    public DamagerItem getDamagerItem() { return damagerItem; }
    public DamagerManager getDamagerManager() { return damagerManager; }
}
