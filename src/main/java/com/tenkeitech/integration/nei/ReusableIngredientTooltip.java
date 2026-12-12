/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.integration.nei;

import java.util.Collections;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.tenkeitech.recipe.ReusableCraftingRecipe;

import codechicken.nei.NEIClientUtils;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.Badge;

/** Adds hints only to an explicitly declared source recipe's cached ingredient slots. */
public final class ReusableIngredientTooltip {

    private ReusableIngredientTooltip() {}

    public static void decorate(IRecipe source, List<PositionedStack> ingredients) {
        if (!(source instanceof ReusableCraftingRecipe reusable) || ingredients == null) return;
        for (PositionedStack ingredient : ingredients) {
            boolean retained = false;
            boolean allRetained = true;
            for (ItemStack permutation : ingredient.items) {
                if (reusable.isReusableIngredient(permutation)) {
                    retained = true;
                } else allRetained = false;
            }
            if (!retained) continue;
            // Vanilla cached crafting stacks have no custom tooltip or badges. Keep the NC badge optional,
            // but show the localized hint even when NEI disables badges for crafting handlers.
            if (allRetained)
                ingredient.setBadges(Collections.singletonList(new Badge(NEIClientUtils.translate("recipe.badge.nc"))));
            ingredient.setTooltipProvider(
                stack -> reusable.isReusableIngredient(stack)
                    ? Collections.singletonList(
                        EnumChatFormatting.YELLOW + StatCollector.translateToLocal("tenkeitech.nei.not_consumed"))
                    : Collections.emptyList());
        }
    }
}
