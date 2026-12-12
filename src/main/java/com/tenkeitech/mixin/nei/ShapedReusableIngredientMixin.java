/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.mixin.nei;

import net.minecraftforge.oredict.ShapedOreRecipe;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tenkeitech.integration.nei.ReusableIngredientTooltip;

import codechicken.nei.recipe.ShapedRecipeHandler;
import codechicken.nei.recipe.ShapedRecipeHandler.CachedShapedRecipe;

@Mixin(value = ShapedRecipeHandler.class, remap = false)
public abstract class ShapedReusableIngredientMixin {

    @Inject(method = "forgeShapedRecipe", at = @At("RETURN"))
    private void tenkeitech$forge(ShapedOreRecipe recipe, CallbackInfoReturnable<CachedShapedRecipe> cir) {
        CachedShapedRecipe cached = cir.getReturnValue();
        if (cached != null) ReusableIngredientTooltip.decorate(recipe, cached.getIngredients());
    }
}
