/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.mixin.nei;

import net.minecraft.item.crafting.ShapedRecipes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.tenkeitech.integration.nei.ReusableIngredientTooltip;

import codechicken.nei.recipe.ShapedRecipeHandler;
import codechicken.nei.recipe.ShapedRecipeHandler.CachedShapedRecipe;

@Mixin(value = CachedShapedRecipe.class, remap = false)
public abstract class CachedShapedReusableIngredientMixin {

    @Inject(
        method = "<init>(Lcodechicken/nei/recipe/ShapedRecipeHandler;Lnet/minecraft/item/crafting/ShapedRecipes;)V",
        at = @At("RETURN"))
    private void tenkeitech$vanilla(ShapedRecipeHandler handler, ShapedRecipes recipe, CallbackInfo ci) {
        ReusableIngredientTooltip.decorate(recipe, ((CachedShapedRecipe) (Object) this).getIngredients());
    }
}
