package io.github.hielkemaps.lobbyplugin.shop;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/** One clickable region of the shop GUI, loaded from {@code shop.buttons.<name>} in config.yml. */
public record ShopButton(
        String id,
        List<Integer> slots,
        String item,
        int modelData,
        String name,
        List<String> lore,
        boolean close,
        String sound,
        float volume,
        float pitch,
        List<String> playerCommands,
        List<String> consoleCommands,
        List<String> messages
) {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final MiniMessage MINI = MiniMessage.miniMessage();

    public static ShopButton fromConfig(String id, ConfigurationSection sec) {
        return new ShopButton(
                id,
                sec.getIntegerList("slots"),
                sec.getString("item", "PAPER"),
                sec.getInt("model-data", 0),
                sec.getString("name", ""),
                sec.getStringList("lore"),
                sec.getBoolean("close", false),
                sec.getString("sound", ""),
                (float) sec.getDouble("volume", 1.0),
                (float) sec.getDouble("pitch", 1.0),
                sec.getStringList("player-commands"),
                sec.getStringList("console-commands"),
                sec.getStringList("messages")
        );
    }

    /** Builds the display item. Ids containing ':' resolve through CraftEngine (or ItemsAdder), anything else is a Material. */
    public ItemStack buildItem() {
        ItemStack stack = null;
        if (item.contains(":")) {
            stack = CraftEngineHook.getItem(item);
            if (stack == null) stack = ItemsAdderHook.getItem(item);
        }
        if (stack == null) {
            Material mat = Material.matchMaterial(item);
            stack = new ItemStack(mat != null ? mat : Material.PAPER);
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            if (modelData != 0) {
                var cmd = meta.getCustomModelDataComponent();
                cmd.setFloats(List.of((float) modelData));
                meta.setCustomModelDataComponent(cmd);
            }
            if (!name.isEmpty()) meta.displayName(noItalic(LEGACY.deserialize(name)));
            if (!lore.isEmpty()) meta.lore(lore.stream().map(l -> noItalic(LEGACY.deserialize(l))).toList());
            meta.addItemFlags(ItemFlag.values());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static Component noItalic(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public void execute(Player player) {
        if (close) player.closeInventory();
        if (!sound.isEmpty()) {
            player.playSound(Sound.sound(Key.key(sound), Sound.Source.MASTER, volume, pitch));
        }
        String playerName = player.getName();
        for (String msg : messages) {
            player.sendMessage(MINI.deserialize(msg.replace("%player_name%", playerName)));
        }
        for (String cmd : playerCommands) {
            player.performCommand(cmd.replace("%player_name%", playerName));
        }
        for (String cmd : consoleCommands) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("%player_name%", playerName));
        }
    }
}
