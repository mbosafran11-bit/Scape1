package com.scape.paper.command;

import com.scape.paper.SCapePaperPlugin;
import com.scape.paper.cape.CapeUrlResolver;
import com.scape.paper.data.PlayerCapeStore;
import com.scape.paper.gui.CapeHistoryMenu;
import com.scape.paper.net.CapeSyncMessenger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public final class ScapeCommand implements CommandExecutor, TabCompleter {

    private final SCapePaperPlugin plugin;
    private final PlayerCapeStore store;
    private final CapeSyncMessenger messenger;
    private final CapeHistoryMenu historyMenu;

    public ScapeCommand(
        SCapePaperPlugin plugin,
        PlayerCapeStore store,
        CapeSyncMessenger messenger,
        CapeHistoryMenu historyMenu
    ) {
        this.plugin = plugin;
        this.store = store;
        this.messenger = messenger;
        this.historyMenu = historyMenu;
    }

    @Override
    public boolean onCommand(
        @NotNull CommandSender sender,
        @NotNull Command command,
        @NotNull String label,
        @NotNull String[] args
    ) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                historyMenu.open(player);
            } else {
                sendUsage(sender);
            }
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("reload")) {
            if (!sender.hasPermission("scape.admin")) {
                sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
                return true;
            }
            plugin.reloadConfig();
            sender.sendMessage(Component.text("SCape configuration reloaded.", NamedTextColor.GREEN));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can run this command.", NamedTextColor.RED));
            return true;
        }

        if (!player.hasPermission("scape.use")) {
            player.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return true;
        }

        switch (sub) {
            case "capes", "history", "gui" -> historyMenu.open(player);
            case "off", "unequip", "clear" -> {
                store.unequip(player.getUniqueId());
                messenger.broadcastClearCape(player.getUniqueId());
                player.sendMessage(Component.text("Cape unequipped.", NamedTextColor.YELLOW));
            }
            case "remove", "delete" -> handleRemove(player, args);
            case "add", "set", "url" -> handleAddUrl(player, args);
            default -> {
                // Allow shorthand `/scape https://...`
                if (args[0].startsWith("http://") || args[0].startsWith("https://") || args[0].contains(".")) {
                    handleAddUrl(player, new String[]{"add", args[0]});
                } else {
                    sendUsage(player);
                }
            }
        }
        return true;
    }

    private void handleAddUrl(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(Component.text("Usage: /scape add <laby.net / skinmc.net / mcskins.net / direct png url>", NamedTextColor.YELLOW));
            return;
        }
        String url = args[1];
        int timeout = plugin.getConfig().getInt("download-timeout-seconds", 10);
        int maxBytes = plugin.getConfig().getInt("max-upload-bytes", 524_288);
        int maxHistory = plugin.getConfig().getInt("max-history", 20);

        player.sendMessage(Component.text("Fetching cape from URL...", NamedTextColor.GRAY));

        Bukkit.getAsyncScheduler().runNow(plugin, task -> {
            try {
                CapeUrlResolver.ResolvedCape resolved = CapeUrlResolver.resolveAndDownload(url, timeout, maxBytes);
                PlayerCapeStore.CapeRecord record = store.saveAndEquip(
                    player.getUniqueId(),
                    resolved.pngBytes(),
                    resolved.label(),
                    resolved.sourceType(),
                    resolved.resolvedUrl(),
                    resolved.width(),
                    resolved.height(),
                    maxHistory
                );
                player.getScheduler().run(plugin, syncTask -> {
                    if (!player.isOnline()) return;
                    messenger.broadcastPlayerCape(player.getUniqueId(), record, resolved.pngBytes());
                    player.sendMessage(
                        Component.text("Applied ", NamedTextColor.GREEN)
                            .append(Component.text(record.label, NamedTextColor.GOLD))
                            .append(Component.text(" (" + resolved.sourceType().label() + " · " + resolved.width() + "x" + resolved.height() + "). Saved to /scape capes.", NamedTextColor.GRAY))
                    );
                }, null);
            } catch (Exception e) {
                player.getScheduler().run(plugin, syncTask -> {
                    if (player.isOnline()) {
                        player.sendMessage(Component.text("Failed to add cape: " + e.getMessage(), NamedTextColor.RED));
                    }
                }, null);
            }
        });
    }

    private void handleRemove(Player player, String[] args) {
        List<PlayerCapeStore.CapeRecord> history = store.getHistory(player.getUniqueId());
        if (history.isEmpty()) {
            player.sendMessage(Component.text("Your cape history is empty.", NamedTextColor.YELLOW));
            return;
        }
        String targetId;
        if (args.length >= 2) {
            try {
                int idx = Integer.parseInt(args[1]) - 1;
                if (idx < 0 || idx >= history.size()) {
                    player.sendMessage(Component.text("Invalid cape slot (1-" + history.size() + ").", NamedTextColor.RED));
                    return;
                }
                targetId = history.get(idx).id;
            } catch (NumberFormatException e) {
                player.sendMessage(Component.text("Usage: /scape remove [slotNumber]", NamedTextColor.YELLOW));
                return;
            }
        } else {
            String active = store.getActiveId(player.getUniqueId());
            targetId = active != null ? active : history.get(0).id;
        }

        String activeBefore = store.getActiveId(player.getUniqueId());
        if (store.removeFromHistory(player.getUniqueId(), targetId)) {
            if (targetId.equals(activeBefore)) {
                messenger.broadcastClearCape(player.getUniqueId());
            }
            player.sendMessage(Component.text("Cape removed from history.", NamedTextColor.GREEN));
        }
    }

    private static void sendUsage(CommandSender sender) {
        sender.sendMessage(Component.text("SCape Commands:", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("  /scape add <url> - Add & equip cape from laby.net, skinmc.net, mcskins.net, or PNG link", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("  /scape capes - Open your cape history & pick a previous cape", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("  /scape off - Unequip your current cape", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("  /scape remove [slot] - Delete a saved cape from history", NamedTextColor.GRAY));
    }

    @Override
    public @Nullable List<String> onTabComplete(
        @NotNull CommandSender sender,
        @NotNull Command command,
        @NotNull String alias,
        @NotNull String[] args
    ) {
        if (args.length == 1) {
            return List.of("add", "capes", "off", "remove", "reload").stream()
                .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT)))
                .toList();
        }
        return List.of();
    }
}
