package io.github.hielkemaps.lobbyplugin;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.CommandPermission;
import io.github.hielkemaps.lobbyplugin.commands.Fly;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class Main extends JavaPlugin {
    public static NamespacedKey SHOP_KEY;

    private EventListener eventListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        SHOP_KEY = new NamespacedKey(this, "shop");

        eventListener = new EventListener(this);
        getServer().getPluginManager().registerEvents(eventListener, this);
        new Fly();

        new CommandAPICommand("lobbyplugin")
                .withSubcommand(new CommandAPICommand("reload")
                        .withPermission(CommandPermission.fromString("lobbyplugin.command.reload"))
                        .executes((sender, args) -> {
                            reloadConfig();
                            eventListener.loadConfig();
                            sender.sendMessage(Component.text("Config reloaded!").color(NamedTextColor.GREEN));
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

        new CommandAPICommand("lobby")
                .withAliases("hub")
                .executes((sender, args) -> {
                    if (sender instanceof Player player) {
                        player.teleport(player.getWorld().getSpawnLocation().add(0.5,0,0.5));
                    }
                })
                .register();
    }
}