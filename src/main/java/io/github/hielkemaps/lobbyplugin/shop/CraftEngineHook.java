package io.github.hielkemaps.lobbyplugin.shop;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;

/**
 * Optional bridge to CraftEngine (replacement for ItemsAdder), accessed via reflection so the plugin
 * builds and runs without it. Titles use CraftEngine's MiniMessage tags: {@code <image:ns:id>}, {@code <shift:N>}.
 */
public final class CraftEngineHook {
    private CraftEngineHook() {}

    public static boolean isPresent() {
        return Bukkit.getPluginManager().getPlugin("CraftEngine") != null;
    }

    /** Deserialises MiniMessage text with CraftEngine's image/shift tags. Returns null if unavailable. */
    public static Component deserialize(String text) {
        if (!isPresent()) return null;
        try {
            Class<?> helper = Class.forName("net.momirealms.craftengine.core.util.AdventureHelper");
            Object mm = helper.getMethod("miniMessage").invoke(null);
            Method des = mm.getClass().getMethod("deserialize", String.class);
            Object c = des.invoke(mm, text);
            return c instanceof Component comp ? comp : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Returns the ItemStack for a CraftEngine item id like {@code hielkemaps:empty}, or null if unavailable. */
    public static ItemStack getItem(String id) {
        if (!isPresent()) return null;
        try {
            Class<?> items = Class.forName("net.momirealms.craftengine.bukkit.api.CraftEngineItems");
            Object def = items.getMethod("byId", String.class).invoke(null, id);
            if (def == null) return null;
            Object stack = def.getClass().getMethod("buildBukkitItem").invoke(def);
            return stack instanceof ItemStack is ? is.clone() : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
