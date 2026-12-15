package com.scape.paper.hook;

import com.scape.paper.SCapePaperPlugin;
import com.scape.paper.data.PlayerCapeStore;
import com.scape.paper.net.CapeSyncMessenger;
import net.skinsrestorer.api.SkinsRestorer;
import net.skinsrestorer.api.SkinsRestorerProvider;
import net.skinsrestorer.api.event.SkinApplyEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Soft integration with SkinsRestorer: whenever SkinsRestorer applies or updates
 * a player's skin, SCape re-syncs active capes cleanly with zero errors or skin glitches.
 */
public final class SkinsRestorerHook {

    private static final AtomicBoolean HOOKED = new AtomicBoolean(false);

    private SkinsRestorerHook() {}

    public static void tryRegister(SCapePaperPlugin plugin, PlayerCapeStore store, CapeSyncMessenger messenger) {
        if (HOOKED.get() || !Bukkit.getPluginManager().isPluginEnabled("SkinsRestorer")) {
            return;
        }
        try {
            SkinsRestorer sr = SkinsRestorerProvider.get();
            if (!HOOKED.compareAndSet(false, true)) {
                return;
            }
            sr.getEventBus().subscribe(plugin, SkinApplyEvent.class, event -> {
                Player target = event.getPlayer(Player.class);
                if (target == null) return;
                // Wait 2 ticks so SkinsRestorer finishes writing the new skin profile before syncing capes
                target.getScheduler().runDelayed(plugin, task -> {
                    if (!target.isOnline()) return;
                    PlayerCapeStore.CapeRecord active = store.getActiveCape(target.getUniqueId());
                    if (active != null) {
                        byte[] bytes = store.loadPngBytes(active);
                        if (bytes != null) {
                            messenger.broadcastPlayerCape(target.getUniqueId(), active, bytes);
                        }
                    }
                    messenger.syncAllToPlayer(target);
                }, null, 2L);
            });
            plugin.getLogger().info("Hooked into SkinsRestorer for glitch-free skin + cape compatibility.");
        } catch (Throwable t) {
            HOOKED.set(false);
            plugin.getLogger().warning("SkinsRestorer detected, but hook failed to initialize: " + t.getMessage());
        }
    }
}
