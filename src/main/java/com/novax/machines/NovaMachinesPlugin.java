package com.novax.machines;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public class NovaMachinesPlugin extends JavaPlugin {
    private MachineManager machineManager;

    @Override
    public void onEnable() {
        this.machineManager = new MachineManager(this);
        this.machineManager.loadData();

        getServer().getPluginManager().registerEvents(new MachineListener(machineManager), this);
        if (getCommand("makine") != null) {
            getCommand("makine").setExecutor(new MachineCommand(machineManager));
        }

        Bukkit.getScheduler().runTaskTimer(this, machineManager::tickAll, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, machineManager::saveData, 2400L, 2400L);
    }

    @Override
    public void onDisable() {
        if (machineManager != null) {
            machineManager.saveData();
            machineManager.cleanupHolograms();
        }
    }
}
