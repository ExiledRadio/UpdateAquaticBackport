package com.exiledradio.updateaquaticbackport.mechanics;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * The kind of a chest where one block is several: Quark's wooden chests keep their wood in the tile entity
 * ({@code TileCustomChest.chestType}) and in the item. Null for every other chest: the block says it all.
 */
final class ChestKinds {

    private static final String QUARK_BLOCK = "vazkii.quark.decoration.block.BlockCustomChest";
    private static final String QUARK_TILE = "vazkii.quark.decoration.tile.TileCustomChest";

    @Nullable
    private static Field tileKind;
    @Nullable
    private static Method itemKind;

    private ChestKinds() {
    }

    @Nullable
    static Object of(TileEntityChest chest) {
        if (!chest.getClass().getName().equals(QUARK_TILE)) {
            return null;
        }
        try {
            return field(chest).get(chest);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Nullable
    static Object of(Block block, ItemStack stack) {
        if (!block.getClass().getName().equals(QUARK_BLOCK)) {
            return null;
        }
        try {
            if (itemKind == null) {
                itemKind = block.getClass().getMethod("getCustomType", ItemStack.class);
            }
            return itemKind.invoke(block, stack);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The kind about to be placed: that of the chest in hand. */
    @Nullable
    static Object held(Block block, EntityLivingBase placer) {
        for (ItemStack stack : placer.getHeldEquipment()) {
            if (stack.getItem() instanceof ItemBlock && ((ItemBlock) stack.getItem()).getBlock() == block) {
                return of(block, stack);
            }
        }
        return null;
    }

    static void set(TileEntityChest chest, @Nullable Object kind) {
        if (kind == null || !chest.getClass().getName().equals(QUARK_TILE)) {
            return;
        }
        try {
            field(chest).set(chest, kind);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field field(TileEntityChest chest) throws NoSuchFieldException {
        if (tileKind == null) {
            tileKind = chest.getClass().getField("chestType");
        }
        return tileKind;
    }
}
