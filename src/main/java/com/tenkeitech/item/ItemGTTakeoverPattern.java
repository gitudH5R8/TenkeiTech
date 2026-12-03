/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.tenkeitech.takeover.TakeoverPattern;

import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.crafting.ICraftingPatternDetails;

/** Internal serialized pattern; AE requests and receives the actual recipe output. */
public final class ItemGTTakeoverPattern extends Item implements ICraftingPatternItem {

    public ItemGTTakeoverPattern() {
        setUnlocalizedName("tenkeitech.gt_takeover_pattern");
        setTextureName("minecraft:paper");
        setMaxStackSize(1);
    }

    public ICraftingPatternDetails getPatternForItem(ItemStack stack, World world) {
        return TakeoverPattern.read(stack);
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        gregtech.api.util.GTRecipe recipe = stack != null && stack.hasTagCompound()
            ? com.tenkeitech.takeover.TakeoverRecipes.find(
                stack.getTagCompound()
                    .getCompoundTag("recipe"))
            : null;
        return recipe == null
            ? net.minecraft.util.StatCollector.translateToLocal("item.tenkeitech.gt_takeover_pattern.name")
            : net.minecraft.util.StatCollector.translateToLocalFormatted(
                "tenkeitech.gui.gt_takeover.order",
                recipe.mOutputs[0].getDisplayName(),
                recipe.mOutputs[0].stackSize);
    }
}
