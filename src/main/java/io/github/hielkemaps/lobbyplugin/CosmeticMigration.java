package io.github.hielkemaps.lobbyplugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.node.Node;
import net.luckperms.api.node.matcher.NodeMatcher;
import org.bukkit.command.CommandSender;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One-off: rename CosmeticsCore unlock permissions to the HMCCosmetics ones in LuckPerms (users + groups).
 * {@code cosmeticscore.user.cosmetics.seeingui.<old>} -> {@code hielkemaps.cosmetic.<new>}; ids that are not in
 * {@code cosmetic-migration.ids} are renamed 1:1, entries there ("old: new") are renamed, and unknown ids listed in
 * {@code cosmetic-migration.drop} are removed. Idempotent - safe to run again.
 */
public final class CosmeticMigration {
    private static final String OLD_PREFIX = "cosmeticscore.user.cosmetics.seeingui.";
    private static final String NEW_PREFIX = "hielkemaps.cosmetic.";

    private CosmeticMigration() {}

    public static void run(Main plugin, CommandSender sender) {
        LuckPerms lp;
        try {
            lp = LuckPermsProvider.get();
        } catch (IllegalStateException e) {
            sender.sendMessage(Component.text("LuckPerms is not loaded.").color(NamedTextColor.RED));
            return;
        }
        Map<String, Object> renames = plugin.getConfig().getConfigurationSection("cosmetic-migration.ids") == null
                ? Map.of() : plugin.getConfig().getConfigurationSection("cosmetic-migration.ids").getValues(false);
        var drop = plugin.getConfig().getStringList("cosmetic-migration.drop");
        sender.sendMessage(Component.text("Cosmetic permission migration started (async)...").color(NamedTextColor.YELLOW));

        NodeMatcher<Node> matcher = NodeMatcher.keyStartsWith(OLD_PREFIX);
        AtomicInteger users = new AtomicInteger(), nodes = new AtomicInteger(), dropped = new AtomicInteger();

        CompletableFuture<Map<UUID, Collection<Node>>> userSearch = lp.getUserManager().searchAll(matcher);
        userSearch.thenCompose(found -> {
            CompletableFuture<?>[] saves = found.entrySet().stream().map(e -> lp.getUserManager().modifyUser(e.getKey(), user -> {
                users.incrementAndGet();
                for (Node old : e.getValue()) {
                    user.data().remove(old);
                    String id = old.getKey().substring(OLD_PREFIX.length());
                    Object mapped = renames.getOrDefault(id, id);
                    if (drop.contains(id)) { dropped.incrementAndGet(); continue; }
                    user.data().add(rebuild(old, NEW_PREFIX + mapped));
                    nodes.incrementAndGet();
                }
            })).toArray(CompletableFuture[]::new);
            return CompletableFuture.allOf(saves);
        }).thenCompose(v -> {
            CompletableFuture<?>[] saves = lp.getGroupManager().getLoadedGroups().stream().map(g -> migrateGroup(lp, g, renames, drop, nodes, dropped)).toArray(CompletableFuture[]::new);
            return CompletableFuture.allOf(saves);
        }).whenComplete((v, err) -> {
            if (err != null) {
                sender.sendMessage(Component.text("Migration failed: " + err).color(NamedTextColor.RED));
                plugin.getLogger().severe("cosmetic migration failed: " + err);
                return;
            }
            String msg = "Cosmetic migration done: " + users.get() + " users, " + nodes.get() + " permissions renamed, " + dropped.get() + " dropped. Run /lp sync on the other servers.";
            sender.sendMessage(Component.text(msg).color(NamedTextColor.GREEN));
            plugin.getLogger().info(msg);
        });
    }

    private static CompletableFuture<Void> migrateGroup(LuckPerms lp, Group g, Map<String, Object> renames, java.util.List<String> drop, AtomicInteger nodes, AtomicInteger dropped) {
        boolean changed = false;
        for (Node n : g.getNodes().stream().filter(n -> n.getKey().startsWith(OLD_PREFIX)).toList()) {
            g.data().remove(n);
            String id = n.getKey().substring(OLD_PREFIX.length());
            changed = true;
            if (drop.contains(id)) { dropped.incrementAndGet(); continue; }
            g.data().add(rebuild(n, NEW_PREFIX + renames.getOrDefault(id, id)));
            nodes.incrementAndGet();
        }
        return changed ? lp.getGroupManager().saveGroup(g) : CompletableFuture.completedFuture(null);
    }

    private static Node rebuild(Node old, String key) {
        return Node.builder(key).value(old.getValue()).expiry(old.getExpiry()).context(old.getContexts()).build();
    }
}
