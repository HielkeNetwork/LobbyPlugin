package io.github.hielkemaps.lobbyplugin.shop;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;

/**
 * Optional bridge to ItemsAdder, accessed via reflection so the plugin builds and runs without it.
 * Used for the custom GUI background (font image in the inventory title) and IA items as buttons.
 */
public final class ItemsAdderHook {
    private ItemsAdderHook() {}

    public static boolean isPresent() {
        return Bukkit.getPluginManager().getPlugin("ItemsAdder") != null;
    }

    /** Replaces {@code :namespace:name:} / {@code :offset_N:} placeholders with the actual font characters. */
    public static String replaceFontImages(String text) {
        if (!isPresent()) return text;
        try {
            Class<?> cls = Class.forName("dev.lone.itemsadder.api.FontImages.FontImageWrapper");
            Method m = cls.getMethod("replaceFontImages", String.class);
            Object result = m.invoke(null, text);
            return result instanceof String s ? s : text;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return text;
        }
    }

    /** Returns the ItemStack for an IA item id like {@code hielkemaps:empty}, or null if unavailable. */
    public static ItemStack getItem(String id) {
        if (!isPresent()) return null;
        try {
            Class<?> cls = Class.forName("dev.lone.itemsadder.api.CustomStack");
            Object stack = cls.getMethod("getInstance", String.class).invoke(null, id);
            if (stack == null) return null;
            Object item = cls.getMethod("getItemStack").invoke(stack);
            return item instanceof ItemStack is ? is.clone() : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
