package com.scape.paper.gui;

import com.scape.paper.SCapePaperPlugin;
import com.scape.paper.cape.CapeSourceType;
import com.scape.paper.data.PlayerCapeStore;
import com.scape.paper.net.CapeSyncMessenger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Interactive Chest GUI opened by /scape capes showing a player's saved cape history.
 */
public final class CapeHistoryMenu implements Listener {

    private static final DateTimeFormatter DATE_FMT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private static final class MenuHolder implements InventoryHolder {
        final Map<Integer, String> slotToRecordId = new HashMap<>();
        Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final SCapePaperPlugin plugin;
    private final PlayerCapeStore store;
    private final CapeSyncMessenger messenger;

    public CapeHistoryMenu(SCapePaperPlugin plugin, PlayerCapeStore store, CapeSyncMessenger messenger) {
        this.plugin = plugin;
        this.store = store;
        this.messenger = messenger;
    }

    public void open(Player player) {
        List<PlayerCapeStore.CapeRecord> history = store.getHistory(player.getUniqueId());
        String activeId = store.getActiveId(player.getUniqueId());
        int uploadCount = store.countUploads(player.getUniqueId());
        int uploadLimit = plugin.getConfig().getInt("upload-limit", 1);

        int rows = Math.max(3, Math.min(6, ((history.size() + 8) / 9) + 1));
        int size = rows * 9;

        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(
            holder,
            size,
            Component.text("SCape History", NamedTextColor.DARK_GRAY)
        );
        holder.inventory = inv;

        int maxItemSlots = size - 9;
        for (int i = 0; i < Math.min(history.size(), maxItemSlots); i++) {
            PlayerCapeStore.CapeRecord r = history.get(i);
            boolean active = r.id.equals(activeId);
            holder.slotToRecordId.put(i, r.id);

            Material mat = switch (r.sourceType) {
                case UPLOAD -> active ? Material.ELYTRA : Material.RED_BANNER;
                case LABYMOD -> active ? Material.ELYTRA : Material.PURPLE_BANNER;
                case SKINMC -> active ? Material.ELYTRA : Material.CYAN_BANNER;
                case MCSKINS -> active ? Material.ELYTRA : Material.ORANGE_BANNER;
                case DIRECT_URL -> active ? Material.ELYTRA : Material.WHITE_BANNER;
            };

            ItemStack item = new ItemStack(mat);
            ItemMeta meta = item.getItemMeta();
            meta.displayName(
                Component.text(r.label, active ? NamedTextColor.GREEN : NamedTextColor.GOLD)
                    .decoration(TextDecoration.ITALIC, false)
            );
            String dateStr = r.addedAtEpochSec > 0
                ? DATE_FMT.format(Instant.ofEpochSecond(r.addedAtEpochSec))
                : "Saved";
            meta.lore(List.of(
                Component.text("Source: " + r.sourceType.label(), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Size: " + r.width + "x" + r.height + " · " + dateStr, NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false),
                Component.empty(),
                active
                    ? Component.text("CURRENTLY EQUIPPED", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false)
                    : Component.text("Left-Click: Equip cape", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false),
                Component.text("Right-Click: Remove from history", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false)
            ));
            item.setItemMeta(meta);
            inv.setItem(i, item);
        }

        // Bottom control row
        int bottomStart = size - 9;
        ItemStack filler = namedItem(Material.GRAY_STAINED_GLASS_PANE, Component.text(" ", NamedTextColor.DARK_GRAY));
        for (int s = bottomStart; s < size; s++) {
            inv.setItem(s, filler);
        }

        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta infoMeta = info.getItemMeta();
        infoMeta.displayName(Component.text("Cape Slots & Upload Limit", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
        infoMeta.lore(List.of(
            Component.text("Uploads Used: " + uploadCount + " / " + uploadLimit, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false),
            Component.text("Add URL: /scape add <laby.net / skinmc.net / mcskins.net / png>", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
        ));
        info.setItemMeta(infoMeta);
        inv.setItem(bottomStart, info);

        inv.setItem(
            bottomStart + 4,
            namedItem(Material.BARRIER, Component.text("Unequip Current Cape", NamedTextColor.RED))
        );
        inv.setItem(
            bottomStart + 8,
            namedItem(Material.ARROW, Component.text("Close", NamedTextColor.WHITE))
        );

        player.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getInventory())) {
            return;
        }

        int slot = event.getSlot();
        int size = event.getInventory().getSize();
        int bottomStart = size - 9;

        if (slot == bottomStart + 4) {
            store.unequip(player.getUniqueId());
            messenger.broadcastClearCape(player.getUniqueId());
            player.sendMessage(Component.text("Cape unequipped.", NamedTextColor.YELLOW));
            open(player);
            return;
        }
        if (slot == bottomStart + 8) {
            player.closeInventory();
            return;
        }

        String recordId = holder.slotToRecordId.get(slot);
        if (recordId == null) return;

        if (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT) {
            String activeBefore = store.getActiveId(player.getUniqueId());
            if (store.removeFromHistory(player.getUniqueId(), recordId)) {
                if (recordId.equals(activeBefore)) {
                    messenger.broadcastClearCape(player.getUniqueId());
                }
                player.sendMessage(Component.text("Removed cape from history.", NamedTextColor.YELLOW));
                open(player);
            }
            return;
        }

        PlayerCapeStore.CapeRecord equipped = store.equipFromHistory(player.getUniqueId(), recordId);
        if (equipped != null) {
            byte[] png = store.loadPngBytes(equipped);
            if (png != null) {
                messenger.broadcastPlayerCape(player.getUniqueId(), equipped, png);
                player.sendMessage(
                    Component.text("Equipped cape ", NamedTextColor.GREEN)
                        .append(Component.text(equipped.label, NamedTextColor.GOLD))
                        .append(Component.text(" from history.", NamedTextColor.GRAY))
                );
            } else {
                player.sendMessage(Component.text("Cached cape texture was missing.", NamedTextColor.RED));
            }
            open(player);
        }
    }

    private static ItemStack namedItem(Material mat, Component name) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(name.decoration(TextDecoration.ITALIC, false));
        stack.setItemMeta(meta);
        return stack;
    }
}
