package com.novax.machines;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Locale;

public class MachineCommand implements CommandExecutor {
    private final MachineManager manager;

    public MachineCommand(MachineManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Bu komut yalnizca oyuncular icindir.");
            return true;
        }

        if (args.length == 0) {
            player.sendMessage(Component.text("§6§l=== NovaMachines v5 Komutlari ==="));
            player.sendMessage(Component.text("§e/makine al <petrol|bakirdemir|radar|depo|jenerator|kablo|benzin>"));
            player.sendMessage(Component.text("§e/makine ulke <UlkeAdi> §7- Ulkeni belirle"));
            player.sendMessage(Component.text("§e/makine guven <OyuncuAdi> §7- Guven listesine ekle"));
            player.sendMessage(Component.text("§e/makine guvenkaldir <OyuncuAdi> §7- Guven listesinden cikar"));
            player.sendMessage(Component.text("§e/makine hattemizle §7- Yakindaki makinenin kablo hatlarini temizle"));
            player.sendMessage(Component.text("§e/makine sinir §7- Yakindaki makinenin alan sinirini partikulle goster"));
            player.sendMessage(Component.text("§e/makine bilgi §7- Ulke ve makine durumunu gor"));
            player.sendMessage(Component.text("§e/makine kaydet §7- Verileri hemen dosyaya kaydet"));
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "al" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("§cKullanim: /makine al <petrol|bakirdemir|radar|depo|jenerator|kablo|benzin>"));
                    return true;
                }
                switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "petrol" -> player.getInventory().addItem(manager.createMachineItem(MachineType.PETROL));
                    case "bakirdemir" -> player.getInventory().addItem(manager.createMachineItem(MachineType.COPPER_IRON));
                    case "radar" -> player.getInventory().addItem(manager.createMachineItem(MachineType.RADAR));
                    case "depo" -> player.getInventory().addItem(manager.createMachineItem(MachineType.FUEL_TANK));
                    case "jenerator" -> player.getInventory().addItem(manager.createMachineItem(MachineType.GENERATOR));
                    case "kablo" -> player.getInventory().addItem(manager.createCableItem(16));
                    case "benzin" -> player.getInventory().addItem(manager.createFuelItem(16));
                    default -> {
                        player.sendMessage(Component.text("§cGecersiz secenek! §7petrol, bakirdemir, radar, depo, jenerator, kablo, benzin"));
                        return true;
                    }
                }
                player.sendMessage(Component.text("§aTek blok makine/esya envanterine eklendi."));
            }
            case "ulke" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("§cKullanim: /makine ulke <UlkeAdi>"));
                    return true;
                }
                String countryName = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                manager.setPlayerCountry(player.getUniqueId(), countryName);
                player.sendMessage(Component.text("§aUlkeniz §e" + countryName + " §aolarak guncellendi!"));
            }
            case "guven" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("§cKullanim: /makine guven <OyuncuAdi>"));
                    return true;
                }
                String targetName = args[1].toLowerCase(Locale.ROOT);
                Player targetOnline = Bukkit.getPlayerExact(args[1]);
                int count = 0;
                for (MachineData m : manager.getAllMachines()) {
                    if (m.getOwner().equals(player.getUniqueId())) {
                        m.getTrustedNames().add(targetName);
                        if (targetOnline != null) {
                            m.getTrustedPlayers().add(targetOnline.getUniqueId());
                        }
                        count++;
                    }
                }
                player.sendMessage(Component.text("§a" + args[1] + " §7icin §e" + count + " §amakinede guven izni verildi."));
            }
            case "guvenkaldir" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("§cKullanim: /makine guvenkaldir <OyuncuAdi>"));
                    return true;
                }
                String targetName = args[1].toLowerCase(Locale.ROOT);
                Player targetOnline = Bukkit.getPlayerExact(args[1]);
                int count = 0;
                for (MachineData m : manager.getAllMachines()) {
                    if (m.getOwner().equals(player.getUniqueId())) {
                        boolean removed = m.getTrustedNames().remove(targetName);
                        if (targetOnline != null && !targetOnline.getUniqueId().equals(player.getUniqueId())) {
                            removed = m.getTrustedPlayers().remove(targetOnline.getUniqueId()) || removed;
                        }
                        if (removed) count++;
                    }
                }
                player.sendMessage(Component.text("§e" + args[1] + " §7icin §e" + count + " §amakinede guven izni kaldirildi."));
            }
            case "hattemizle" -> {
                MachineData nearest = findNearestOwnedOrOp(player, 8.0);
                if (nearest == null) {
                    player.sendMessage(Component.text("§c8 blok yakininda size ait bir makine bulunamadi."));
                    return true;
                }
                manager.clearConnections(nearest.getId());
                player.sendMessage(Component.text("§a" + nearest.getType().getDisplayName() + " §7baglanti hatlari temizlendi."));
            }
            case "sinir" -> {
                MachineData nearest = findNearestAny(player, 12.0);
                if (nearest == null) {
                    player.sendMessage(Component.text("§c12 blok yakininda makine bulunamadi."));
                    return true;
                }
                manager.showAreaParticles(nearest, Particle.FLAME);
                player.sendMessage(Component.text("§6" + nearest.getType().getDisplayName() + " §7siniri §e(" + nearest.getAreaSize() + "x" + nearest.getAreaSize() + ") §7gosterildi."));
            }
            case "bilgi" -> {
                String c = manager.getPlayerCountry(player.getUniqueId());
                long owned = manager.getAllMachines().stream().filter(m -> m.getOwner().equals(player.getUniqueId())).count();
                player.sendMessage(Component.text("§6Ulkeniz: §e" + c + " §7| §6Makineleriniz: §e" + owned));
            }
            case "kaydet" -> {
                manager.saveData();
                player.sendMessage(Component.text("§aTum makine, kablo ve ulke verileri kaydedildi."));
            }
            default -> player.sendMessage(Component.text("§cBilinmeyen alt komut. /makine yazarak listeyi gor."));
        }
        return true;
    }

    private MachineData findNearestOwnedOrOp(Player player, double maxDist) {
        MachineData best = null;
        double bestDist = maxDist;
        for (MachineData m : manager.getAllMachines()) {
            if (m.getCenter().getWorld() == null || !m.getCenter().getWorld().equals(player.getWorld())) continue;
            if (!m.getOwner().equals(player.getUniqueId()) && !player.isOp()) continue;
            double d = m.getCenter().distance(player.getLocation());
            if (d <= bestDist) {
                bestDist = d;
                best = m;
            }
        }
        return best;
    }

    private MachineData findNearestAny(Player player, double maxDist) {
        MachineData best = null;
        double bestDist = maxDist;
        for (MachineData m : manager.getAllMachines()) {
            if (m.getCenter().getWorld() == null || !m.getCenter().getWorld().equals(player.getWorld())) continue;
            double d = m.getCenter().distance(player.getLocation());
            if (d <= bestDist) {
                bestDist = d;
                best = m;
            }
        }
        return best;
    }
}
