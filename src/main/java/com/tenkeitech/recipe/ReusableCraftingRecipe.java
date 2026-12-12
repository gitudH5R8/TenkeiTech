/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.recipe;

import net.minecraft.item.ItemStack;

/** Recipe-local display contract; actual ingredient retention remains owned by the crafting implementation. */
public interface ReusableCraftingRecipe {

    /** Display stacks may use zero quantity to represent a catalyst. */
    boolean isReusableIngredient(ItemStack ingredient);
}
