package com.gtnewhorizon.gtnhlib.util.data;

import java.util.Objects;

import javax.annotation.Nonnull;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import com.gtnewhorizon.gtnhlib.util.ItemUtil;

import cpw.mods.fml.common.registry.GameRegistry;

/**
 * A lazy-loaded item. Useful for making a static final reference to a item. Can also be used to simplify references to
 * static final items in optional methods.
 *
 * <pre>
 * {@code
 * private static final LazyItem SOME_OPTIONAL_ITEM = new LazyItem(Mods.SomeMod, "foo");
 *
 * {@literal @}Optional.Method(modid = Names.SOME_MOD)
 * public static void doSomething(ItemStack stack) {
 *   if (SOME_OPTIONAL_BLOCK.matches(stack)) {
 *      ...
 *   }
 * }
 * </pre>
 */
public class LazyItem extends Lazy<ImmutableItemMeta> implements ImmutableItemMeta {

    private final IMod mod;

    public LazyItem(IMod mod, String itemName, int meta) {
        super(() -> {
            // Throwing instead of returning null: Lazy caches a null result forever, so an item whose mod loads
            // later would never become available. Throwing leaves the Lazy uninitialized, and the next get()
            // retries.
            if (!mod.isModLoaded()) throw new IllegalStateException(
                    "cannot get() LazyItem " + mod.getID() + ":" + itemName + " because its mod is not loaded");

            Item item = GameRegistry.findItem(mod.getID(), itemName);

            Objects.requireNonNull(item, "could not find item: " + mod.getID() + ":" + itemName);

            return new ItemMeta(item, meta);
        });

        this.mod = mod;
    }

    public LazyItem(IMod mod, String itemName) {
        this(mod, itemName, 0);
    }

    public LazyItem(IMod mod, ItemStackSupplier getter) {
        super(() -> {
            if (!mod.isModLoaded()) throw new IllegalStateException(
                    "cannot get() LazyItem " + mod.getID() + " because its mod is not loaded");

            ItemStack stack = getter.get();

            if (stack == null || stack.getItem() == null) throw new IllegalStateException(
                    "could not find item from supplier for mod " + mod.getID());

            return new ItemMeta(stack.getItem(), ItemUtil.getStackMeta(stack));
        });

        this.mod = mod;
    }

    public LazyItem(IMod mod, ItemSupplier getter, int meta) {
        super(() -> {
            if (!mod.isModLoaded()) throw new IllegalStateException(
                    "cannot get() LazyItem " + mod.getID() + " because its mod is not loaded");

            Item item = getter.get();

            if (item == null) throw new IllegalStateException(
                    "could not find item from supplier for mod " + mod.getID());

            return new ItemMeta(item, meta);
        });

        this.mod = mod;
    }

    public LazyItem(IMod mod, ItemSupplier getter) {
        this(mod, getter, 0);
    }

    /** Checks if the parent mod is loaded. */
    public boolean isLoaded() {
        return mod.isModLoaded();
    }

    public IMod getMod() {
        return mod;
    }

    @Override
    @Nonnull
    public Item getItem() {
        return get().getItem();
    }

    @Override
    public int getItemMeta() {
        return get().getItemMeta();
    }

    @Override
    public boolean matches(Item other, int metaOther) {
        if (!isLoaded()) return false;

        final ImmutableItemMeta bm;
        try {
            bm = get();
        } catch (IllegalStateException e) {
            // Item not (yet) available: nothing can match it.
            return false;
        }

        return bm.getItem() == other
                && (bm.getItemMeta() == metaOther || bm.getItemMeta() == OreDictionary.WILDCARD_VALUE
                        || metaOther == OreDictionary.WILDCARD_VALUE);
    }

    @Override
    public boolean matches(ItemStack stack) {
        if (stack == null) return false;

        return matches(stack.getItem(), ItemUtil.getStackMeta(stack));
    }

    /**
     * Converts this LazyItem to an ItemStack. Returns null if the parent mod isn't loaded, or if the item is not
     * (yet) available.
     */
    @Override
    public ItemStack toStack(int amount) {
        if (!isLoaded()) return null;

        final ImmutableItemMeta bm;
        try {
            bm = get();
        } catch (IllegalStateException e) {
            return null;
        }

        return bm.toStack(amount);
    }
}
