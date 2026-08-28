package io.github.hielkemaps.lobbyplugin;

import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticEquipEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Everyone may open the wardrobe and browse; equipping any cosmetic additionally needs
 * {@code wardrobe.equip-permission} (VIP+). Only registered when HMCCosmetics is loaded.
 */
public final class CosmeticEquipGate implements Listener {
    private final Main plugin;
    private final Map<UUID, Long> lastMessage = new HashMap<>();

    public CosmeticEquipGate(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEquip(PlayerCosmeticEquipEvent event) {
        String perm = plugin.getConfig().getString("wardrobe.equip-permission", "");
        if (perm.isEmpty()) return;
        Player player = event.getUser().getPlayer();
        if (player == null || player.hasPermission(perm)) return;
        event.setCancelled(true);
        String msg = plugin.getConfig().getString("wardrobe.equip-no-permission-message", "");
        long now = System.currentTimeMillis();
        if (!msg.isEmpty() && now - lastMessage.getOrDefault(player.getUniqueId(), 0L) > 1500) {
            lastMessage.put(player.getUniqueId(), now);
            player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
        }
    }
}
