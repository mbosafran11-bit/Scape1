package com.scape.paper;

import com.scape.paper.command.ScapeCommand;
import com.scape.paper.data.PlayerCapeStore;
import com.scape.paper.gui.CapeHistoryMenu;
import com.scape.paper.hook.SkinsRestorerHook;
import com.scape.paper.net.CapeSyncMessenger;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;

public final class SCapePaperPlugin extends JavaPlugin implements Listener {

    private PlayerCapeStore store;
    private CapeSyncMessenger messenger;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            this.store = new PlayerCapeStore(getDataFolder());
        } catch (IOException e) {
            getLogger().severe("Could not initialize SCape storage: " + e.getMessage());
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        this.messenger = new CapeSyncMessenger(this, store);
        this.messenger.register();

        CapeHistoryMenu historyMenu = new CapeHistoryMenu(this, store, messenger);
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getPluginManager().registerEvents(historyMenu, this);

        PluginCommand cmd = getCommand("scape");
        if (cmd != null) {
            ScapeCommand executor = new ScapeCommand(this, store, messenger, historyMenu);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        SkinsRestorerHook.tryRegister(this, store, messenger);
        getLogger().info("SCape Paper plugin enabled for Minecraft 26.2.");
    }

    @Override
    public void onDisable() {
        if (messenger != null) {
            messenger.unregister();
        }
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if ("SkinsRestorer".equalsIgnoreCase(event.getPlugin().getName())) {
            SkinsRestorerHook.tryRegister(this, store, messenger);
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        player.getScheduler().runDelayed(this, task -> {
            if (!player.isOnline()) return;
            messenger.syncAllToPlayer(player);
            PlayerCapeStore.CapeRecord active = store.getActiveCape(player.getUniqueId());
            if (active != null) {
                byte[] bytes = store.loadPngBytes(active);
                if (bytes != null) {
                    messenger.broadcastPlayerCape(player.getUniqueId(), active, bytes);
                }
            }
        }, null, 10L);
    }

    @EventHandler
    public void onChannelRegister(PlayerRegisterChannelEvent event) {
        if (!CapeSyncMessenger.CHANNEL_SYNC.equals(event.getChannel())) {
            return;
        }
        Player player = event.getPlayer();
        player.getScheduler().runDelayed(this, task -> {
            if (player.isOnline()) {
                messenger.syncAllToPlayer(player);
            }
        }, null, 2L);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        messenger.clearPending(event.getPlayer().getUniqueId());
    }
}
