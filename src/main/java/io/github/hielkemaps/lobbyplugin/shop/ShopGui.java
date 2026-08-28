package io.github.hielkemaps.lobbyplugin.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The lobby shop menu (replaces the UltimateGUI "shop" GUI).
 * Layout, items and click actions come from the {@code shop} section of config.yml.
 */
public class ShopGui implements Listener {
    private final Plugin plugin;
    private String title;
    private int rows;
    private final List<ShopButton> buttons = new ArrayList<>();

    public ShopGui(Plugin plugin) {
        this.plugin = plugin;
        loadConfig();
    }

    public void loadConfig() {
        ConfigurationSection shop = plugin.getConfig().getConfigurationSection("shop");
        buttons.clear();
        if (shop == null) {
            title = "Shop";
            rows = 6;
            return;
        }
        title = shop.getString("title", "Shop");
        rows = Math.max(1, Math.min(6, shop.getInt("rows", 6)));
        ConfigurationSection bs = shop.getConfigurationSection("buttons");
        if (bs != null) {
            for (String key : bs.getKeys(false)) {
                ConfigurationSection sec = bs.getConfigurationSection(key);
                if (sec != null) buttons.add(ShopButton.fromConfig(key, sec));
            }
        }
    }

    /** Logs what the menu would contain - used to diagnose client/packet-side rewriting. */
    public void debugDump() {
        var gson = net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson();
        String replaced = ItemsAdderHook.replaceFontImages(title);
        plugin.getLogger().info("[shop-debug] IA present=" + ItemsAdderHook.isPresent()
                + " title raw='" + title + "' replaced='" + replaced + "' codepoints="
                + replaced.codePoints().mapToObj(Integer::toHexString).toList());
        for (ShopButton button : buttons) {
            var stack = button.buildItem();
            var meta = stack.getItemMeta();
            plugin.getLogger().info("[shop-debug] " + button.id() + " item=" + button.item()
                    + " material=" + stack.getType()
                    + " name=" + (meta != null && meta.hasDisplayName() ? gson.serialize(meta.displayName()) : "-")
                    + " lore=" + (meta != null && meta.hasLore() ? meta.lore().stream().map(gson::serialize).toList() : "-")
                    + " cmd=" + (meta != null && meta.hasCustomModelData() ? meta.getCustomModelData() : "-")
                    + " itemModel=" + (meta != null && meta.hasItemModel() ? meta.getItemModel() : "-"));
        }
    }

    public void open(Player player) {
        Holder holder = new Holder();
        Component titleComponent = CraftEngineHook.deserialize(title);
        if (titleComponent == null) {
            titleComponent = LegacyComponentSerializer.legacyAmpersand()
                    .deserialize(ItemsAdderHook.replaceFontImages(title));
        }
        titleComponent = titleComponent.colorIfAbsent(NamedTextColor.WHITE);
        Inventory inv = Bukkit.createInventory(holder, rows * 9, titleComponent);
        holder.inventory = inv;

        for (ShopButton button : buttons) {
            for (int slot : button.slots()) {
                if (slot < 0 || slot >= inv.getSize()) continue;
                inv.setItem(slot, button.buildItem());
                holder.slotMap.put(slot, button);
            }
        }
        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder holder)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != holder.inventory) return;
        if (!(e.getWhoClicked() instanceof Player player)) return;

        ShopButton button = holder.slotMap.get(e.getSlot());
        if (button != null) button.execute(player);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) {
            e.setCancelled(true);
        }
    }

    /** Marker holder so we can recognise our own inventory in click events. */
    private static class Holder implements InventoryHolder {
        Inventory inventory;
        final Map<Integer, ShopButton> slotMap = new HashMap<>();

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
