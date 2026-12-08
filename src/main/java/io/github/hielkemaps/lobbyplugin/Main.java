package io.github.hielkemaps.lobbyplugin;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.CommandPermission;
import dev.jorel.commandapi.arguments.EntitySelectorArgument;
import io.github.hielkemaps.lobbyplugin.commands.Fly;
import io.github.hielkemaps.lobbyplugin.shop.ShopGui;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class Main extends JavaPlugin {
    public static NamespacedKey SHOP_KEY;
    private static ShopGui shopGui;

    private EventListener eventListener;

    public static ShopGui getShopGui() {
        return shopGui;
    }

    /** Opens the cosmetics wardrobe for a player if they have the configured permission; otherwise sends the deny message. */
    public void openWardrobe(Player player) {
        String perm = getConfig().getString("wardrobe.permission", "");
        if (!perm.isEmpty() && !player.hasPermission(perm)) {
            String msg = getConfig().getString("wardrobe.no-permission-message", "");
            if (!msg.isEmpty()) player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            return;
        }
        // The HMCCosmetics wardrobe is in the lobby world and won't open from another dimension (lobby parkour):
        // bring the player back to the lobby spawn first and open it once they've arrived.
        if (!player.getWorld().equals(EventListener.lobbyWorld())) {
            player.teleport(EventListener.lobbySpawn());
            EventListener.resetToLobby(player);
            getServer().getScheduler().runTaskLater(this, () -> {
                if (player.isOnline()) runWardrobeCommands(player);
            }, 5L);
            return;
        }
        runWardrobeCommands(player);
    }

    private void runWardrobeCommands(Player player) {
        for (String cmd : getConfig().getStringList("wardrobe.console-commands")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("%player_name%", player.getName()));
        }
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // Merge new default keys (e.g. the shop section) into an existing config.yml
        getConfig().options().copyDefaults(true);
        saveConfig();
        SHOP_KEY = new NamespacedKey(this, "shop");

        eventListener = new EventListener(this);
        getServer().getPluginManager().registerEvents(eventListener, this);
        shopGui = new ShopGui(this);
        getServer().getPluginManager().registerEvents(shopGui, this);
        if (getServer().getPluginManager().getPlugin("HMCCosmetics") != null) {
            getServer().getPluginManager().registerEvents(new CosmeticEquipGate(this), this);
        }
        new Fly();

        if (getConfig().getBoolean("shop.debug", false)) {
            // Run after ItemsAdder has loaded its contents (async, a few seconds after enable)
            getServer().getScheduler().runTaskLater(this, () -> shopGui.debugDump(), 20L * 8);
        }

        new CommandAPICommand("shop")
                .executesPlayer((player, args) -> {
                    shopGui.open(player);
                })
                .register();

        new CommandAPICommand("lobbyplugin")
                .withSubcommand(new CommandAPICommand("reload")
                        .withPermission(CommandPermission.fromString("lobbyplugin.command.reload"))
                        .executes((sender, args) -> {
                            reloadConfig();
                            eventListener.loadConfig();
                            shopGui.loadConfig();
                            sender.sendMessage(Component.text("Config reloaded!").color(NamedTextColor.GREEN));
                        }))
                .withSubcommand(new CommandAPICommand("migratecosmetics")
                        .withPermission(CommandPermission.fromString("lobbyplugin.command.migratecosmetics"))
                        .executes((sender, args) -> {
                            CosmeticMigration.run(this, sender);
                        }))
                .withSubcommand(new CommandAPICommand("setshop")
                        .withPermission(CommandPermission.fromString("lobbyplugin.command.setshop"))
                        .executes((sender, args) -> {
                            if (!(sender instanceof Player player)) return;
                            Block target = player.getTargetBlockExact(5);
                            if (target == null || target.getType() != Material.CHEST) {
                                player.sendMessage(Component.text("You must be looking at a chest!").color(NamedTextColor.RED));
                                return;
                            }
                            Chest chest = (Chest) target.getState();
                            if (chest.getPersistentDataContainer().has(SHOP_KEY, PersistentDataType.BOOLEAN)) {
                                chest.getPersistentDataContainer().remove(SHOP_KEY);
                                chest.update();
                                player.sendMessage(Component.text("Chest unmarked as shop.").color(NamedTextColor.YELLOW));
                            } else {
                                chest.getPersistentDataContainer().set(SHOP_KEY, PersistentDataType.BOOLEAN, true);
                                chest.update();
                                player.sendMessage(Component.text("Chest marked as shop!").color(NamedTextColor.GREEN));
                            }
                        }))
                .register();

        // /wardrobe [player]: VIP+ gate (config wardrobe.permission) in front of the HMCCosmetics wardrobe. The
        // HMCC command itself runs from console so players never need hmccosmetics.* permissions. Console/OP may
        // pass a player (used by the UltraCosmetics main-menu button: "wardrobe %player%").
        new CommandAPICommand("wardrobe")
                .withOptionalArguments(new EntitySelectorArgument.OnePlayer("player")
                        .withPermission(CommandPermission.fromString("lobbyplugin.command.wardrobe.other")))
                .executes((sender, args) -> {
                    Player target = (Player) args.getOptional("player").orElse(sender instanceof Player p ? p : null);
                    if (target == null) {
                        sender.sendMessage(Component.text("Usage: /wardrobe <player>").color(NamedTextColor.RED));
                        return;
                    }
                    openWardrobe(target);
                })
                .register();

        new CommandAPICommand("lobby")
                .withAliases("hub")
                .executes((sender, args) -> {
                    if (sender instanceof Player player) {
                        player.teleport(EventListener.lobbySpawn());
                        EventListener.resetToLobby(player);
                    }
                })
                .register();
    }
}