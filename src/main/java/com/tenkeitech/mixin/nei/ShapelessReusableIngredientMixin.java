/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.mixin.nei;

import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tenkeitech.integration.nei.ReusableIngredientTooltip;

import codechicken.nei.recipe.ShapelessRecipeHandler;
import codechicken.nei.recipe.ShapelessRecipeHandler.CachedShapelessRecipe;

/** Preserves the original recipe's reuse declaration when NEI builds a shapeless display. */
@Mixin(value = ShapelessRecipeHandler.class, remap = false)
public abstract class ShapelessReusableIngredientMixin {

    @Inject(method = "shapelessRecipe", at = @At("RETURN"))
    private void tenkeitech$vanilla(ShapelessRecipes recipe, CallbackInfoReturnable<CachedShapelessRecipe> cir) {
        CachedShapelessRecipe cached = cir.getReturnValue();
        if (cached != null) ReusableIngredientTooltip.decorate(recipe, cached.getIngredients());
    }

    @Inject(method = "forgeShapelessRecipe", at = @At("RETURN"))
    private void tenkeitech$forge(ShapelessOreRecipe recipe, CallbackInfoReturnable<CachedShapelessRecipe> cir) {
        CachedShapelessRecipe cached = cir.getReturnValue();
        if (cached != null) ReusableIngredientTooltip.decorate(recipe, cached.getIngredients());
    }
}
