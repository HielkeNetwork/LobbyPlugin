package io.github.hielkemaps.lobbyplugin;

import io.github.hielkemaps.lobbyplugin.wrapper.PlayerManager;
import io.github.hielkemaps.lobbyplugin.wrapper.PlayerWrapper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

public class EventListener implements Listener {
    /** Scoreboard tag set by lobby parkour. Tagged players play like on a normal map: no lobby rules or perks. */
    public static final String INGAME_TAG = "ingame";

    private final Plugin plugin;
    private Material launchPadPlate;
    private Material launchPadBase;
    private double launchForward;
    private double launchUpward;

    public EventListener(Plugin plugin) {
        this.plugin = plugin;
        loadConfig();
    }

    /** The lobby is the server's main world; other dimensions (lobby parkour) never count as the lobby. */
    public static World lobbyWorld() {
        return Bukkit.getWorlds().get(0);
    }

    public static Location lobbySpawn() {
        return lobbyWorld().getSpawnLocation().add(0.5, 0, 0.5);
    }

    public static boolean isInGame(Player player) {
        return player.getScoreboardTags().contains(INGAME_TAG);
    }

    /** Back to the lobby: drop the "ingame" tag so lobby rules (no damage, double jump, /fly) apply again. */
    public static void resetToLobby(Player player) {
        player.removeScoreboardTag(INGAME_TAG);
        if (player.getGameMode() == GameMode.ADVENTURE || player.getGameMode() == GameMode.SURVIVAL) {
            player.setAllowFlight(true);
        }
    }

    public void loadConfig() {
        launchPadPlate = Material.valueOf(plugin.getConfig().getString("launchpad.plate"));
        launchPadBase = Material.valueOf(plugin.getConfig().getString("launchpad.base"));
        launchForward = plugin.getConfig().getDouble("launchpad.strength.forward");
        launchUpward = plugin.getConfig().getDouble("launchpad.strength.upward");
    }

    @EventHandler
    public void onPressurePlate(PlayerInteractEvent e) {
        if (e.getAction() != Action.PHYSICAL) return;

        Block block = e.getClickedBlock();
        if (block == null || block.getType() != launchPadPlate) return;

        Block baseBlock = block.getRelative(BlockFace.DOWN);
        if (baseBlock.getType() != launchPadBase) return;

        Player player = e.getPlayer();
        if (isInGame(player)) return;
        Vector direction = player.getLocation().getDirection().multiply(launchForward).setY(launchUpward);
        player.setVelocity(direction);

        player.playSound(player.getLocation(), Sound.ENTITY_BREEZE_SHOOT, 1.0f, 1.0f);

        int[] ticks = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, (task) -> {
            if (ticks[0]++ >= 4) {
                task.cancel();
                return;
            }
            Location particleLoc = player.getLocation().add(
                    Math.random() * 0.6 - 0.3,
                    0.5 + Math.random() * 0.4 - 0.2,
                    Math.random() * 0.6 - 0.3
            );
            player.getWorld().spawnParticle(Particle.GUST, particleLoc, 1, 0.3, 0.1, 0.3, 0.01);  }, 2L, 2L);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent e) {
        Player player = e.getPlayer();

        // Teleport to spawn and set flight
        player.teleport(lobbySpawn());
        player.setGameMode(GameMode.ADVENTURE);
        resetToLobby(player);

        Component border = LegacyComponentSerializer.legacyAmpersand()
                .deserialize("&8&m+---------------***---------------+");

        Component website = LegacyComponentSerializer.legacyAmpersand()
                .deserialize("&r  &2&lWEBSITE &fhielkemaps.com")
                .clickEvent(ClickEvent.openUrl("https://hielkemaps.com"))
                .hoverEvent(HoverEvent.showText(Component.text("Click to visit!")));

        Component discord = LegacyComponentSerializer.legacyAmpersand()
                .deserialize("&r  &9&lDISCORD &ddiscord.gg/6RzKxbH")
                .clickEvent(ClickEvent.openUrl("https://discord.gg/6RzKxbH"))
                .hoverEvent(HoverEvent.showText(Component.text("Click to join!")));

        Component welcome = LegacyComponentSerializer.legacyAmpersand()
                .deserialize("&r    &7Welcome, &b&n" + player.getName() + "&r &7to the Server!");

        Component empty = Component.empty();

        player.sendMessage(border);
        player.sendMessage(empty);
        player.sendMessage(welcome);
        player.sendMessage(empty);
        player.sendMessage(website);
        player.sendMessage(discord);
        player.sendMessage(empty);
        player.sendMessage(border);

        // Disable default join message
        e.joinMessage(null);
    }

    // Dying in lobby parkour respawns the player at their own spawnpoint (checkpoint) and keeps the "ingame" tag.
    // Without a spawnpoint they respawn at the lobby spawn and lobby rules apply again.
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerRespawn(PlayerRespawnEvent e) {
        Player player = e.getPlayer();
        if (isInGame(player)) {
            Location spawnPoint = player.getRespawnLocation();
            if (spawnPoint != null) {
                e.setRespawnLocation(spawnPoint);
                return;
            }
        }
        e.setRespawnLocation(lobbySpawn());
        resetToLobby(player);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent e) {
        e.quitMessage(null);

        // Dismount the player so vehicles don't get stuck with a disconnected rider (from DismountOnDisconnect)
        Player player = e.getPlayer();
        if (player.isInsideVehicle() && player.getVehicle() != null) {
            player.getVehicle().eject();
        }
    }

    @EventHandler
    public void onFoodLevelChange(FoodLevelChangeEvent e) {
        e.setCancelled(true);
        if (e.getEntity() instanceof Player) {
            e.getEntity().setFoodLevel(20);
        }
    }

    @EventHandler(ignoreCancelled = true)   // lets other plugins (HielkeEmotes freeze) veto the double jump
    public void onDoubleJump(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (isInGame(player)) return;
        PlayerWrapper playerWrapper = PlayerManager.getPlayer(player);

        if(!playerWrapper.isCanFly() && player.getGameMode() == GameMode.ADVENTURE){
            event.setCancelled(true);

            player.setVelocity(player.getLocation().getDirection().multiply(2).setY(1));
            player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation(), 15);
            player.playSound(player.getLocation(), Sound.ENTITY_BAT_TAKEOFF, 1, 1);
            player.setAllowFlight(false);
        }
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (isInGame(player)) {
            // Lobby parkour: no double jump and no /fly (creative/spectator keep their own flight)
            GameMode mode = player.getGameMode();
            if (player.getAllowFlight() && (mode == GameMode.ADVENTURE || mode == GameMode.SURVIVAL)) {
                player.setFlying(false);
                player.setAllowFlight(false);
            }
            return;
        }
        if(player.isOnGround() && !player.getAllowFlight()) {
            player.setAllowFlight(true);
        }
    }

    @EventHandler
    public void OnPlayerInteract(PlayerInteractEvent e) {
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock().getType() == Material.CHEST) {
            Chest chest = (Chest) e.getClickedBlock().getState();
            if(chest.getPersistentDataContainer().has(Main.SHOP_KEY, PersistentDataType.BOOLEAN)){
                e.setCancelled(true);
                Main.getShopGui().open(e.getPlayer());
            }
        }
    }

    // Prevent adventure-mode players from interacting with decorative blocks (from NoBlockInteract)
    @EventHandler
    public void onBlockInteract(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        if (block == null) return;
        if (e.getPlayer().getGameMode() != GameMode.ADVENTURE) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Material type = block.getType();
        if (Tag.FLOWER_POTS.isTagged(type)
                || Tag.WOODEN_TRAPDOORS.isTagged(type)
                || Tag.WOODEN_DOORS.isTagged(type)
                || type == Material.SWEET_BERRY_BUSH) {
            e.setCancelled(true);
        }
    }

    // Prevent farmland from being trampled (from NoFarmTrample)
    @EventHandler
    public void onFarmTrample(PlayerInteractEvent e) {
        if (e.getAction() != Action.PHYSICAL || !e.hasBlock()) return;
        Block block = e.getClickedBlock();
        if (block != null && block.getType() == Material.FARMLAND) {
            e.setCancelled(true);
        }
    }

    // Players never take damage (from NoPlayerDamage), except in lobby parkour ("ingame" tag)
    @EventHandler
    public void onPlayerDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player player) {
            if (isInGame(player)) return;
            e.setCancelled(true);
            if (player.getFireTicks() > 0) {
                player.setFireTicks(0);
            }
        }
    }
}
