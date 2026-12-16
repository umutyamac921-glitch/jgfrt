package com.novax.machines;

import org.bukkit.Material;

public enum MachineType {
    PETROL(
            "Petrol Makinesi",
            Material.BLAST_FURNACE,
            Material.POLISHED_BLACKSTONE_SLAB,
            10,
            1000.0,
            1000.0,
            8.0,
            10
    ),
    COPPER_IRON(
            "Bakir ve Demir Makinesi",
            Material.FURNACE,
            Material.STONE_BRICK_SLAB,
            10,
            1000.0,
            1000.0,
            8.0,
            10
    ),
    RADAR(
            "Radar Sistemi",
            Material.REDSTONE_BLOCK,
            Material.RED_SANDSTONE_SLAB,
            7,
            1000.0,
            1000.0,
            2.0,
            5
    ),
    FUEL_TANK(
            "Benzin Deposu",
            Material.BARREL,
            Material.OAK_SLAB,
            7,
            5000.0,
            1000.0,
            0.0,
            5
    ),
    GENERATOR(
            "Jenerator",
            Material.RESPAWN_ANCHOR,
            Material.SMOOTH_STONE_SLAB,
            7,
            2500.0,
            2500.0,
            0.0,
            5
    );

    private final String displayName;
    private final Material blockMaterial;
    private final Material floorMaterial;
    private final int areaSize;
    private final double maxFuel;
    private final double maxEnergy;
    private final double energyPerTick;
    private final int productionIntervalSeconds;

    MachineType(
            String displayName,
            Material blockMaterial,
            Material floorMaterial,
            int areaSize,
            double maxFuel,
            double maxEnergy,
            double energyPerTick,
            int productionIntervalSeconds
    ) {
        this.displayName = displayName;
        this.blockMaterial = blockMaterial;
        this.floorMaterial = floorMaterial;
        this.areaSize = areaSize;
        this.maxFuel = maxFuel;
        this.maxEnergy = maxEnergy;
        this.energyPerTick = energyPerTick;
        this.productionIntervalSeconds = productionIntervalSeconds;
    }

    public String getDisplayName() { return displayName; }
    public Material getBlockMaterial() { return blockMaterial; }
    public Material getFloorMaterial() { return floorMaterial; }
    public int getAreaSize() { return areaSize; }
    public double getMaxFuel() { return maxFuel; }
    public double getMaxEnergy() { return maxEnergy; }
    public double getEnergyPerTick() { return energyPerTick; }
    public int getProductionIntervalSeconds() { return productionIntervalSeconds; }
}
