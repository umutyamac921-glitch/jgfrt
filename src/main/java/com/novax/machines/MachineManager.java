package com.novax.machines;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class MachineManager {
    private final NovaMachinesPlugin plugin;
    private final NamespacedKey machineTypeKey;
    private final NamespacedKey specialItemKey;

    private final Map<UUID, MachineData> machines = new LinkedHashMap<>();
    private final Map<UUID, String> playerCountries = new HashMap<>();
    private final Map<UUID, UUID> pendingCableStart = new HashMap<>();

    private final File dataFile;

    public MachineManager(NovaMachinesPlugin plugin) {
        this.plugin = plugin;
        this.machineTypeKey = new NamespacedKey(plugin, "machine_type");
        this.specialItemKey = new NamespacedKey(plugin, "special_item");
        this.dataFile = new File(plugin.getDataFolder(), "machines.yml");
    }

    public String getPlayerCountry(UUID uuid) {
        return playerCountries.computeIfAbsent(uuid, k -> "Ulke-" + k.toString().substring(0, 4).toUpperCase());
    }

    public void setPlayerCountry(UUID uuid, String country) {
        playerCountries.put(uuid, country);
        for (MachineData data : machines.values()) {
            if (data.getOwner().equals(uuid)) {
                data.setCountry(country);
                data.getTrustedPlayers().add(uuid);
            }
            if (country.equalsIgnoreCase(data.getCountry())) {
                data.getTrustedPlayers().add(uuid);
            }
        }
    }

    public boolean isPlayerAllowed(MachineData machine, Player player) {
        if (machine.getTrustedPlayers().contains(player.getUniqueId())) return true;
        if (machine.getTrustedNames().contains(player.getName().toLowerCase(Locale.ROOT))) return true;
        String pCountry = getPlayerCountry(player.getUniqueId());
        return pCountry.equalsIgnoreCase(machine.getCountry());
    }

    public ItemStack createMachineItem(MachineType type) {
        ItemStack item = new ItemStack(type.getBlockMaterial());
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("§6§l" + type.getDisplayName() + " §8[Tek Blok -> " + type.getAreaSize() + "x" + type.getAreaSize() + "]"));
        meta.lore(List.of(
                Component.text("§7Elde: §fTek blok olarak gelir."),
                Component.text("§7Birakinca: §eOtomatik " + type.getAreaSize() + "x" + type.getAreaSize() + " §7alan ve sinir olusturur."),
                Component.text("§7Kablo baglantisi: §cKirmizi/Redstone Uc Noktasindan §7yapilir.")
        ));
        meta.getPersistentDataContainer().set(machineTypeKey, PersistentDataType.STRING, type.name());
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createCableItem(int amount) {
        ItemStack item = new ItemStack(Material.REDSTONE, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("§c§lRedstone Kablo"));
        meta.lore(List.of(
                Component.text("§7Makinelerin/Jeneratorun §cKablo Ucuna §7sag tikla."),
                Component.text("§71. Kaynak uc -> 2. Hedef uc"),
                Component.text("§eBenzin Deposu -> Jenerator -> Makineler")
        ));
        meta.getPersistentDataContainer().set(specialItemKey, PersistentDataType.STRING, "CABLE");
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createFuelItem(int amount) {
        ItemStack item = new ItemStack(Material.BLAZE_POWDER, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("§6§lBenzin Bidonu"));
        meta.lore(List.of(
                Component.text("§7Benzin Deposuna sag tiklayarak §e+250 Benzin §7ekle.")
        ));
        meta.getPersistentDataContainer().set(specialItemKey, PersistentDataType.STRING, "FUEL");
        item.setItemMeta(meta);
        return item;
    }

    public MachineType getMachineTypeFromItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String val = item.getItemMeta().getPersistentDataContainer().get(machineTypeKey, PersistentDataType.STRING);
        if (val == null) return null;
        try {
            return MachineType.valueOf(val);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public String getSpecialItemType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(specialItemKey, PersistentDataType.STRING);
    }

    public boolean canPlaceArea(Location center, int areaSize) {
        World world = center.getWorld();
        if (world == null) return false;
        int radius = areaSize / 2;
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();

        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                Location checkLoc = new Location(world, x, cy, z);
                if (findMachineByCenter(checkLoc) != null || isPortAt(checkLoc) != null) {
                    return false;
                }
            }
        }
        return true;
    }

    public Location findFreePortLocation(Location center, int areaSize) {
        World world = center.getWorld();
        if (world == null) return center.clone().add(1, 0, 0);

        int radius = areaSize / 2;
        int[][] candidates = {
                {1, 0, 0},
                {-1, 0, 0},
                {0, 0, 1},
                {0, 0, -1},
                {radius, 0, radius},
                {-radius, 0, radius},
                {radius, 0, -radius},
                {-radius, 0, -radius}
        };
        for (int[] off : candidates) {
            Block b = world.getBlockAt(center.getBlockX() + off[0], center.getBlockY() + off[1], center.getBlockZ() + off[2]);
            if (b.getType().isAir()) {
                return b.getLocation();
            }
        }
        return center.clone().add(1, 1, 0);
    }

    private void buildAreaBorder(MachineData data) {
        World world = data.getCenter().getWorld();
        if (world == null) return;

        int radius = data.getAreaSize() / 2;
        int cx = data.getCenter().getBlockX();
        int cy = data.getCenter().getBlockY();
        int cz = data.getCenter().getBlockZ();

        data.getPlacedFloorBlocks().clear();

        int minX = cx - radius;
        int maxX = cx + radius;
        int minZ = cz - radius;
        int maxZ = cz + radius;

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                boolean onEdge = (x == minX || x == maxX || z == minZ || z == maxZ);
                if (!onEdge) continue;
                if (x == cx && z == cz) continue;
                if (x == data.getPortLocation().getBlockX() && z == data.getPortLocation().getBlockZ()) continue;

                Block under = world.getBlockAt(x, cy - 1, z);
                if (under.getType().isAir()) {
                    under.setType(data.getType().getFloorMaterial());
                    data.getPlacedFloorBlocks().add(under.getLocation());
                }

                Block surface = world.getBlockAt(x, cy, z);
                if (surface.getType().isAir()) {
                    surface.setType(data.getType().getFloorMaterial());
                    data.getPlacedFloorBlocks().add(surface.getLocation());
                }
            }
        }
    }

    public MachineData placeMachine(Player player, Location center, MachineType type) {
        UUID id = UUID.randomUUID();
        String country = getPlayerCountry(player.getUniqueId());
        Location port = findFreePortLocation(center, type.getAreaSize());

        MachineData data = new MachineData(id, type, center, port, player.getUniqueId(), country);
        for (Map.Entry<UUID, String> entry : playerCountries.entrySet()) {
            if (entry.getValue().equalsIgnoreCase(country)) {
                data.getTrustedPlayers().add(entry.getKey());
            }
        }

        center.getBlock().setType(type.getBlockMaterial());
        buildAreaBorder(data);
        // Kablo baglanti uc noktasi
        port.getBlock().setType(Material.REDSTONE_TORCH);

        spawnHologram(data);
        machines.put(id, data);
        updateHologram(data);
        showAreaParticles(data, Particle.ELECTRIC_SPARK);
        return data;
    }

    public void showAreaParticles(MachineData data, Particle particle) {
        World world = data.getCenter().getWorld();
        if (world == null) return;
        int radius = data.getAreaSize() / 2;
        double y = data.getCenter().getBlockY() + 0.35;
        int minX = data.getCenter().getBlockX() - radius;
        int maxX = data.getCenter().getBlockX() + radius;
        int minZ = data.getCenter().getBlockZ() - radius;
        int maxZ = data.getCenter().getBlockZ() + radius;

        for (int x = minX; x <= maxX; x++) {
            world.spawnParticle(particle, x + 0.5, y, minZ + 0.5, 1, 0, 0, 0, 0);
            world.spawnParticle(particle, x + 0.5, y, maxZ + 0.5, 1, 0, 0, 0, 0);
        }
        for (int z = minZ; z <= maxZ; z++) {
            world.spawnParticle(particle, minX + 0.5, y, z + 0.5, 1, 0, 0, 0, 0);
            world.spawnParticle(particle, maxX + 0.5, y, z + 0.5, 1, 0, 0, 0, 0);
        }
    }

    public void showCableBeam(Location fromPort, Location toPort) {
        World world = fromPort.getWorld();
        if (world == null || !world.equals(toPort.getWorld())) return;

        Location start = fromPort.clone().add(0.5, 0.5, 0.5);
        Location end = toPort.clone().add(0.5, 0.5, 0.5);
        double distance = start.distance(end);
        int steps = Math.max(4, (int) (distance * 4));

        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double x = start.getX() + (end.getX() - start.getX()) * t;
            double y = start.getY() + (end.getY() - start.getY()) * t;
            double z = start.getZ() + (end.getZ() - start.getZ()) * t;
            world.spawnParticle(Particle.DUST, x, y, z, 1, new Particle.DustOptions(Color.RED, 1.15f));
        }
    }

    public boolean removeMachine(UUID machineId) {
        MachineData data = machines.remove(machineId);
        if (data == null) return false;

        if (data.getHologramUuid() != null) {
            Entity ent = Bukkit.getEntity(data.getHologramUuid());
            if (ent != null) ent.remove();
        }

        if (data.getCenter().getWorld() != null) {
            data.getCenter().getBlock().setType(Material.AIR);
            if (data.getPortLocation().getBlock().getType() == Material.REDSTONE_TORCH) {
                data.getPortLocation().getBlock().setType(Material.AIR);
            }
            for (Location fl : data.getPlacedFloorBlocks()) {
                Block b = fl.getBlock();
                if (b.getType() == data.getType().getFloorMaterial()) {
                    b.setType(Material.AIR);
                }
            }
        }

        for (MachineData other : machines.values()) {
            other.getConnectedTargets().remove(machineId);
            other.getIncomingSources().remove(machineId);
        }
        return true;
    }

    public void clearConnections(UUID machineId) {
        MachineData m = machines.get(machineId);
        if (m == null) return;
        for (UUID targetId : new ArrayList<>(m.getConnectedTargets())) {
            MachineData t = machines.get(targetId);
            if (t != null) t.getIncomingSources().remove(machineId);
        }
        for (UUID srcId : new ArrayList<>(m.getIncomingSources())) {
            MachineData s = machines.get(srcId);
            if (s != null) s.getConnectedTargets().remove(machineId);
        }
        m.getConnectedTargets().clear();
        m.getIncomingSources().clear();
        updateHologram(m);
    }

    private void spawnHologram(MachineData data) {
        World world = data.getCenter().getWorld();
        if (world == null) return;
        Location holoLoc = data.getCenter().clone().add(0.5, 2.1, 0.5);
        TextDisplay display = world.spawn(holoLoc, TextDisplay.class, td -> {
            td.setBillboard(Display.Billboard.CENTER);
            td.setSeeThrough(true);
            td.setShadowed(true);
            td.setBackgroundColor(Color.fromARGB(150, 12, 16, 26));
            td.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    new AxisAngle4f(0f, 0f, 0f, 1f),
                    new Vector3f(1.05f, 1.05f, 1.05f),
                    new AxisAngle4f(0f, 0f, 0f, 1f)
            ));
            td.text(Component.text("§eYukleniyor..."));
        });
        data.setHologramUuid(display.getUniqueId());
    }

    public void updateHologram(MachineData data) {
        TextDisplay td = null;
        if (data.getHologramUuid() != null) {
            Entity ent = Bukkit.getEntity(data.getHologramUuid());
            if (ent instanceof TextDisplay found) {
                td = found;
            }
        }
        if (td == null) {
            spawnHologram(data);
            if (data.getHologramUuid() != null) {
                Entity ent = Bukkit.getEntity(data.getHologramUuid());
                if (ent instanceof TextDisplay found) td = found;
            }
        }
        if (td == null) return;

        String statusText = switch (data.getType()) {
            case GENERATOR -> {
                if (data.getFuel() <= 0.5) yield "§cBenzin Yok (Durdu)";
                if (data.getConnectedTargets().isEmpty()) yield "§eHat Baglantisi Bekleniyor";
                yield data.isSendingEnergy()
                        ? "§aEnerji Gonderiliyor §7(" + data.getConnectedTargets().size() + " hat)"
                        : "§eBeklemede";
            }
            case FUEL_TANK -> {
                if (data.getFuel() <= 0.5) yield "§cDepo Bos";
                yield data.isTransferringFuel()
                        ? "§aJeneratore Benzin Aktariliyor"
                        : "§eAktarim Hazir §7(" + data.getConnectedTargets().size() + " hat)";
            }
            case RADAR -> {
                boolean powered = data.getEnergy() >= data.getType().getEnergyPerTick();
                yield powered
                        ? "§bUlke: §f" + data.getCountry() + " §7| §aAktif"
                        : "§bUlke: §f" + data.getCountry() + " §7| §cEnerji Bekleniyor";
            }
            case PETROL, COPPER_IRON -> data.getEnergy() >= data.getType().getEnergyPerTick()
                    ? "§aUretim Calisiyor §7(" + data.getWorkCounter() + "/" + data.getType().getProductionIntervalSeconds() + "s)"
                    : "§cEnerji Yok (Calismiyor)";
        };

        String line1 = "§6§l" + data.getType().getDisplayName() + " §8[" + data.getAreaSize() + "x" + data.getAreaSize() + "]";
        String line2 = "§eBenzin: §f" + (int) Math.floor(data.getFuel()) + "§7/" + (int) data.getType().getMaxFuel();
        String line3 = "§bEnerji: §f" + (int) Math.floor(data.getEnergy()) + "§7/" + (int) data.getType().getMaxEnergy();
        String line4 = "§7Durum: " + statusText;

        td.text(Component.text(line1 + "
" + line2 + "
" + line3 + "
" + line4));
    }

    public void tickAll() {
        for (MachineData tank : machines.values()) {
            if (tank.getType() != MachineType.FUEL_TANK) continue;
            boolean activeTransfer = false;

            if (tank.getFuel() > 0.1) {
                for (UUID targetId : new ArrayList<>(tank.getConnectedTargets())) {
                    MachineData gen = machines.get(targetId);
                    if (gen != null && gen.getType() == MachineType.GENERATOR && gen.getFuel() < gen.getType().getMaxFuel()) {
                        double space = gen.getType().getMaxFuel() - gen.getFuel();
                        double transfer = Math.min(40.0, Math.min(tank.getFuel(), space));
                        tank.setFuel(tank.getFuel() - transfer);
                        gen.setFuel(gen.getFuel() + transfer);
                        activeTransfer = true;
                        showCableBeam(tank.getPortLocation(), gen.getPortLocation());
                    }
                }
            }
            tank.setTransferringFuel(activeTransfer);
        }

        for (MachineData gen : machines.values()) {
            if (gen.getType() != MachineType.GENERATOR) continue;

            List<MachineData> poweredTargets = new ArrayList<>();
            for (UUID targetId : new ArrayList<>(gen.getConnectedTargets())) {
                MachineData target = machines.get(targetId);
                if (target != null && target.getType() != MachineType.GENERATOR && target.getType() != MachineType.FUEL_TANK) {
                    if (target.getEnergy() < target.getType().getMaxEnergy()) {
                        poweredTargets.add(target);
                    }
                }
            }

            boolean hasFuel = gen.getFuel() >= 3.0;
            boolean active = hasFuel && !poweredTargets.isEmpty();
            gen.setSendingEnergy(active);

            if (active) {
                gen.setFuel(gen.getFuel() - 3.0);
                gen.setEnergy(gen.getEnergy() + 28.0);
                double share = 28.0 / poweredTargets.size();
                for (MachineData target : poweredTargets) {
                    target.setEnergy(target.getEnergy() + share);
                    showCableBeam(gen.getPortLocation(), target.getPortLocation());
                }
            } else {
                gen.setEnergy(gen.getEnergy() - 4.0);
            }
        }

        for (MachineData m : machines.values()) {
            if (m.getType() == MachineType.PETROL || m.getType() == MachineType.COPPER_IRON) {
                double need = m.getType().getEnergyPerTick();
                if (m.getEnergy() >= need) {
                    m.setEnergy(m.getEnergy() - need);
                    m.setWorkCounter(m.getWorkCounter() + 1);

                    if (m.getWorkCounter() >= m.getType().getProductionIntervalSeconds()) {
                        m.setWorkCounter(0);
                        World world = m.getCenter().getWorld();
                        if (world != null) {
                            Location dropLoc = m.getCenter().clone().add(0.5, 1.3, 0.5);
                            if (m.getType() == MachineType.PETROL) {
                                world.dropItemNaturally(dropLoc, createFuelItem(1));
                            } else {
                                ItemStack drop = (Math.random() < 0.5)
                                        ? new ItemStack(Material.RAW_COPPER, 2)
                                        : new ItemStack(Material.RAW_IRON, 2);
                                world.dropItemNaturally(dropLoc, drop);
                            }
                            world.spawnParticle(Particle.HAPPY_VILLAGER, dropLoc, 8, 0.3, 0.3, 0.3, 0.02);
                        }
                    }
                } else {
                    m.setWorkCounter(0);
                }
            } else if (m.getType() == MachineType.RADAR) {
                World world = m.getCenter().getWorld();
                if (world != null && m.getEnergy() >= m.getType().getEnergyPerTick()) {
                    m.setEnergy(m.getEnergy() - m.getType().getEnergyPerTick());
                    double half = m.getAreaSize() / 2.0;
                    long now = System.currentTimeMillis();
                    if (now - m.getLastRadarAlertMillis() >= 5000L) {
                        for (Player p : world.getPlayers()) {
                            if (!isPlayerAllowed(m, p) && isInsideBox(p.getLocation(), m.getCenter(), half)) {
                                m.setLastRadarAlertMillis(now);
                                sendRadarAlert(m, p);
                                break;
                            }
                        }
                    }
                }
            }

            updateHologram(m);
        }
    }

    private void sendRadarAlert(MachineData radar, Player intruder) {
        Component alert = Component.text(
                "§c§l[RADAR - " + radar.getCountry() + "] §e" + intruder.getName() +
                        " §coyuncu siniri gecti! §7(" + radar.getAreaSize() + "x" + radar.getAreaSize() + " bolge)"
        );
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (isPlayerAllowed(radar, online)) {
                online.sendMessage(alert);
            }
        }
    }

    private boolean isInsideBox(Location loc, Location center, double half) {
        if (loc.getWorld() == null || center.getWorld() == null) return false;
        if (!loc.getWorld().equals(center.getWorld())) return false;
        return Math.abs(loc.getX() - (center.getBlockX() + 0.5)) <= half + 0.5 &&
               Math.abs(loc.getZ() - (center.getBlockZ() + 0.5)) <= half + 0.5 &&
               Math.abs(loc.getY() - center.getBlockY()) <= 4.0;
    }

    public MachineData findMachineByCenter(Location clicked) {
        if (clicked == null || clicked.getWorld() == null) return null;
        for (MachineData m : machines.values()) {
            if (m.getCenter().getWorld() == null || !m.getCenter().getWorld().equals(clicked.getWorld())) continue;
            if (m.getCenter().getBlockX() == clicked.getBlockX() &&
                m.getCenter().getBlockY() == clicked.getBlockY() &&
                m.getCenter().getBlockZ() == clicked.getBlockZ()) {
                return m;
            }
        }
        return null;
    }

    // Sadece kablo baglanti ucunu (REDSTONE_TORCH) dondurur
    public MachineData isPortAt(Location clicked) {
        if (clicked == null || clicked.getWorld() == null) return null;
        for (MachineData m : machines.values()) {
            if (m.getPortLocation().getWorld() == null || !m.getPortLocation().getWorld().equals(clicked.getWorld())) continue;
            if (m.getPortLocation().getBlockX() == clicked.getBlockX() &&
                m.getPortLocation().getBlockY() == clicked.getBlockY() &&
                m.getPortLocation().getBlockZ() == clicked.getBlockZ()) {
                return m;
            }
        }
        return null;
    }

    public MachineData findByBlockOrPort(Location clicked) {
        MachineData byCenter = findMachineByCenter(clicked);
        return byCenter != null ? byCenter : isPortAt(clicked);
    }

    public boolean connectCable(UUID fromId, UUID toId) {
        if (fromId.equals(toId)) return false;
        MachineData from = machines.get(fromId);
        MachineData to = machines.get(toId);
        if (from == null || to == null) return false;

        if (from.getType() == MachineType.FUEL_TANK && to.getType() != MachineType.GENERATOR) {
            return false;
        }
        if (from.getType() == MachineType.GENERATOR && (to.getType() == MachineType.FUEL_TANK || to.getType() == MachineType.GENERATOR)) {
            return false;
        }
        if (from.getType() != MachineType.FUEL_TANK && from.getType() != MachineType.GENERATOR) {
            return false;
        }

        from.getConnectedTargets().add(toId);
        to.getIncomingSources().add(fromId);
        showCableBeam(from.getPortLocation(), to.getPortLocation());
        updateHologram(from);
        updateHologram(to);
        return true;
    }

    public void saveData() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            return;
        }

        YamlConfiguration yaml = new YamlConfiguration();
        ConfigurationSection countriesSec = yaml.createSection("countries");
        for (Map.Entry<UUID, String> e : playerCountries.entrySet()) {
            countriesSec.set(e.getKey().toString(), e.getValue());
        }

        ConfigurationSection machinesSec = yaml.createSection("machines");
        for (MachineData m : machines.values()) {
            ConfigurationSection s = machinesSec.createSection(m.getId().toString());
            s.set("type", m.getType().name());
            s.set("world", m.getCenter().getWorld() != null ? m.getCenter().getWorld().getName() : "world");
            s.set("x", m.getCenter().getBlockX());
            s.set("y", m.getCenter().getBlockY());
            s.set("z", m.getCenter().getBlockZ());
            s.set("px", m.getPortLocation().getBlockX());
            s.set("py", m.getPortLocation().getBlockY());
            s.set("pz", m.getPortLocation().getBlockZ());
            s.set("owner", m.getOwner().toString());
            s.set("country", m.getCountry());
            s.set("fuel", m.getFuel());
            s.set("energy", m.getEnergy());
            s.set("trusted", m.getTrustedPlayers().stream().map(UUID::toString).toList());
            s.set("trustedNames", new ArrayList<>(m.getTrustedNames()));
            s.set("targets", m.getConnectedTargets().stream().map(UUID::toString).toList());
        }

        try {
            yaml.save(dataFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Makine verileri kaydedilemedi: " + ex.getMessage());
        }
    }

    public void loadData() {
        if (!dataFile.exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(dataFile);

        ConfigurationSection countriesSec = yaml.getConfigurationSection("countries");
        if (countriesSec != null) {
            for (String key : countriesSec.getKeys(false)) {
                try {
                    playerCountries.put(UUID.fromString(key), countriesSec.getString(key, "Ulke"));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        ConfigurationSection machinesSec = yaml.getConfigurationSection("machines");
        if (machinesSec == null) return;

        Map<UUID, List<UUID>> pendingTargets = new HashMap<>();

        for (String key : machinesSec.getKeys(false)) {
            ConfigurationSection s = machinesSec.getConfigurationSection(key);
            if (s == null) continue;
            try {
                UUID id = UUID.fromString(key);
                MachineType type = MachineType.valueOf(s.getString("type", "PETROL"));
                World world = Bukkit.getWorld(s.getString("world", "world"));
                if (world == null) continue;

                Location center = new Location(world, s.getInt("x"), s.getInt("y"), s.getInt("z"));
                Location port = new Location(world, s.getInt("px"), s.getInt("py"), s.getInt("pz"));
                UUID owner = UUID.fromString(s.getString("owner"));
                String country = s.getString("country", getPlayerCountry(owner));

                MachineData data = new MachineData(id, type, center, port, owner, country);
                data.setFuel(s.getDouble("fuel", 0.0));
                data.setEnergy(s.getDouble("energy", 0.0));

                for (String tUuid : s.getStringList("trusted")) {
                    try {
                        data.getTrustedPlayers().add(UUID.fromString(tUuid));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                for (String tName : s.getStringList("trustedNames")) {
                    if (tName != null && !tName.isBlank()) {
                        data.getTrustedNames().add(tName.toLowerCase(Locale.ROOT));
                    }
                }

                List<UUID> targets = new ArrayList<>();
                for (String targetStr : s.getStringList("targets")) {
                    try {
                        targets.add(UUID.fromString(targetStr));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                pendingTargets.put(id, targets);

                center.getBlock().setType(type.getBlockMaterial());
                buildAreaBorder(data);
                port.getBlock().setType(Material.REDSTONE_TORCH);
                spawnHologram(data);
                machines.put(id, data);
            } catch (Exception ex) {
                plugin.getLogger().warning("Makine kaydi yuklenemedi (" + key + "): " + ex.getMessage());
            }
        }

        for (Map.Entry<UUID, List<UUID>> entry : pendingTargets.entrySet()) {
            MachineData src = machines.get(entry.getKey());
            if (src == null) continue;
            for (UUID targetId : entry.getValue()) {
                MachineData dst = machines.get(targetId);
                if (dst != null) {
                    src.getConnectedTargets().add(targetId);
                    dst.getIncomingSources().add(src.getId());
                }
            }
        }

        for (MachineData m : machines.values()) {
            updateHologram(m);
        }
    }

    public UUID getPendingCableStart(UUID playerId) { return pendingCableStart.get(playerId); }
    public void setPendingCableStart(UUID playerId, UUID machineId) { pendingCableStart.put(playerId, machineId); }
    public void clearPendingCableStart(UUID playerId) { pendingCableStart.remove(playerId); }
    public MachineData getMachine(UUID id) { return machines.get(id); }
    public Collection<MachineData> getAllMachines() { return machines.values(); }

    public void cleanupHolograms() {
        for (MachineData m : machines.values()) {
            if (m.getHologramUuid() != null) {
                Entity ent = Bukkit.getEntity(m.getHologramUuid());
                if (ent != null) ent.remove();
            }
        }
    }
}
