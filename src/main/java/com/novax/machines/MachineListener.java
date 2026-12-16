package com.novax.machines;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class MachineListener implements Listener {
    private final MachineManager manager;

    public MachineListener(MachineManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        MachineType type = manager.getMachineTypeFromItem(event.getItemInHand());
        if (type == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();

        if (!manager.canPlaceArea(event.getBlockPlaced().getLocation(), type.getAreaSize())) {
            player.sendMessage(Component.text("§cBu alanda baska bir makine bulunuyor! (" + type.getAreaSize() + "x" + type.getAreaSize() + " bolge cakismasi)"));
            return;
        }

        MachineData placed = manager.placeMachine(player, event.getBlockPlaced().getLocation(), type);
        player.sendMessage(Component.text(
                "§a" + type.getDisplayName() + " tek bloktan otomatik §e" + type.getAreaSize() + "x" + type.getAreaSize() + " §aalan olarak kuruldu! " +
                "§cKablo Ucu: §f" + placed.getPortLocation().getBlockX() + ", " +
                placed.getPortLocation().getBlockY() + ", " + placed.getPortLocation().getBlockZ()
        ));
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        MachineData machine = manager.findByBlockOrPort(event.getBlock().getLocation());
        if (machine == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!machine.getOwner().equals(player.getUniqueId()) && !player.isOp()) {
            player.sendMessage(Component.text("§cBu makineyi yalnizca sahibi veya OP kaldirabilir!"));
            return;
        }

        manager.removeMachine(machine.getId());
        player.getInventory().addItem(manager.createMachineItem(machine.getType()));
        player.sendMessage(Component.text("§e" + machine.getType().getDisplayName() + " kaldirildi ve tek blok olarak envanterinize iade edildi."));
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        String special = manager.getSpecialItemType(hand);

        // Redstone kablo ile baglanti: SADECE kablo baglanti ucuna (REDSTONE_TORCH) tiklanarak yapilir
        if ("CABLE".equals(special) || hand.getType().name().equals("REDSTONE")) {
            MachineData portMachine = manager.isPortAt(event.getClickedBlock().getLocation());
            if (portMachine == null) {
                if (manager.findMachineByCenter(event.getClickedBlock().getLocation()) != null) {
                    event.setCancelled(true);
                    player.sendMessage(Component.text("§c[KABLO] Kablo baglantisi sadece §eKablo Ucuna §c(Redstone Mesale) sag tiklanarak yapilir!"));
                }
                return;
            }

            event.setCancelled(true);
            UUID startId = manager.getPendingCableStart(player.getUniqueId());
            if (startId == null) {
                manager.setPendingCableStart(player.getUniqueId(), portMachine.getId());
                player.sendMessage(Component.text(
                        "§c[KABLO] §7Baslangic ucu secildi: §e" + portMachine.getType().getDisplayName() +
                        " §7-> Simdi hedef makinenin kablo ucuna sag tikla."
                ));
            } else {
                MachineData from = manager.getMachine(startId);
                manager.clearPendingCableStart(player.getUniqueId());
                if (from == null) return;

                boolean ok = manager.connectCable(from.getId(), portMachine.getId());
                if (ok) {
                    player.sendMessage(Component.text(
                            "§a[KABLO] Hat baglandi: §e" + from.getType().getDisplayName() +
                            " §7==> §e" + portMachine.getType().getDisplayName()
                    ));
                } else {
                    player.sendMessage(Component.text(
                            "§c[KABLO] Hatali hat! Gecerli akis: Benzin Deposu -> Jenerator -> Uretim/Radar Makineleri."
                    ));
                }
            }
            return;
        }

        MachineData targetMachine = manager.findMachineByCenter(event.getClickedBlock().getLocation());
        if (targetMachine == null) return;

        if ("FUEL".equals(special) || hand.getType().name().contains("BLAZE_POWDER")) {
            if (targetMachine.getType() == MachineType.FUEL_TANK) {
                event.setCancelled(true);
                targetMachine.setFuel(targetMachine.getFuel() + 250.0);
                hand.setAmount(hand.getAmount() - 1);
                manager.updateHologram(targetMachine);
                player.sendMessage(Component.text("§6Benzin Deposuna §e+250 Benzin §6eklendi! §7(Toplam: " + (int) targetMachine.getFuel() + ")"));
            }
        }
    }
}
