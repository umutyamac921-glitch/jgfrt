package com.novax.machines;

import org.bukkit.Location;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class MachineData {
    private final UUID id;
    private final MachineType type;
    private final Location center;
    private final Location portLocation;
    private final UUID owner;
    private String country;
    private final Set<UUID> trustedPlayers = new HashSet<>();
    private final Set<String> trustedNames = new HashSet<>();
    private final Set<UUID> connectedTargets = new HashSet<>();
    private final Set<UUID> incomingSources = new HashSet<>();
    private final List<Location> placedFloorBlocks = new ArrayList<>();

    private double fuel;
    private double energy;
    private boolean sendingEnergy;
    private boolean transferringFuel;
    private int workCounter;
    private long lastRadarAlertMillis;
    private UUID hologramUuid;

    public MachineData(UUID id, MachineType type, Location center, Location portLocation, UUID owner, String country) {
        this.id = id;
        this.type = type;
        this.center = center.clone();
        this.portLocation = portLocation != null ? portLocation.clone() : center.clone().add(1, 0, 0);
        this.owner = owner;
        this.country = country;
        this.trustedPlayers.add(owner);
        this.fuel = 0.0;
        this.energy = 0.0;
        this.sendingEnergy = false;
        this.transferringFuel = false;
        this.workCounter = 0;
        this.lastRadarAlertMillis = 0L;
    }

    public UUID getId() { return id; }
    public MachineType getType() { return type; }
    public Location getCenter() { return center; }
    public Location getPortLocation() { return portLocation; }
    public UUID getOwner() { return owner; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public Set<UUID> getTrustedPlayers() { return trustedPlayers; }
    public Set<String> getTrustedNames() { return trustedNames; }
    public Set<UUID> getConnectedTargets() { return connectedTargets; }
    public Set<UUID> getIncomingSources() { return incomingSources; }
    public List<Location> getPlacedFloorBlocks() { return placedFloorBlocks; }

    public double getFuel() { return fuel; }
    public void setFuel(double fuel) {
        this.fuel = Math.max(0.0, Math.min(type.getMaxFuel(), fuel));
    }

    public double getEnergy() { return energy; }
    public void setEnergy(double energy) {
        this.energy = Math.max(0.0, Math.min(type.getMaxEnergy(), energy));
    }

    public boolean isSendingEnergy() { return sendingEnergy; }
    public void setSendingEnergy(boolean sendingEnergy) { this.sendingEnergy = sendingEnergy; }

    public boolean isTransferringFuel() { return transferringFuel; }
    public void setTransferringFuel(boolean transferringFuel) { this.transferringFuel = transferringFuel; }

    public int getWorkCounter() { return workCounter; }
    public void setWorkCounter(int workCounter) { this.workCounter = workCounter; }

    public long getLastRadarAlertMillis() { return lastRadarAlertMillis; }
    public void setLastRadarAlertMillis(long lastRadarAlertMillis) { this.lastRadarAlertMillis = lastRadarAlertMillis; }

    public UUID getHologramUuid() { return hologramUuid; }
    public void setHologramUuid(UUID hologramUuid) { this.hologramUuid = hologramUuid; }
}
