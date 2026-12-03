/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.mixin.gt5u;

import java.util.stream.Stream;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tenkeitech.takeover.TakeoverExecution;
import com.tenkeitech.takeover.TakeoverProcessingAccess;
import com.tenkeitech.takeover.TakeoverRecipes;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.ParallelHelper;

/** GTNL replaces the GT implementations; retain its calculations while sharing the takeover transaction. */
@Pseudo
@Mixin(targets = "com.science.gtnl.utils.recipes.GTNLProcessingLogic", remap = false)
public abstract class GTTakeoverGTNLProcessingMixin {

    @Unique
    private TakeoverExecution tenkeitech$current() {
        return ((TakeoverProcessingAccess) this).tenkeitech$execution();
    }

    @WrapMethod(method = "process")
    private CheckRecipeResult tenkeitech$singleRun(Operation<CheckRecipeResult> original) {
        return ((TakeoverProcessingAccess) this).tenkeitech$processTakeover(original::call);
    }

    @Inject(method = "findRecipeMatches", at = @At("HEAD"), cancellable = true)
    private void tenkeitech$selectedRecipe(RecipeMap<?> map, CallbackInfoReturnable<Stream<GTRecipe>> cir) {
        TakeoverExecution execution = tenkeitech$current();
        if (execution == null) return;
        GTRecipe recipe = TakeoverRecipes.find(execution.task.recipe);
        cir.setReturnValue(recipe == null ? Stream.empty() : Stream.of(recipe));
    }

    @Inject(method = "prepareCatalyst", at = @At("HEAD"), cancellable = true)
    private void tenkeitech$privateCatalysts(ItemStack[] inputs, CallbackInfoReturnable<ItemStack[]> cir) {
        TakeoverExecution execution = tenkeitech$current();
        if (execution != null) cir.setReturnValue(inputs);
    }

    @Inject(method = "deduplicateInputItems", at = @At("HEAD"), cancellable = true)
    private void tenkeitech$keepItemBacking(ItemStack[] inputs, CallbackInfoReturnable<ItemStack[]> cir) {
        // The private inputs are already condensed. Preserve the exact backing objects used by commit().
        if (tenkeitech$current() != null) cir.setReturnValue(inputs);
    }

    @Inject(method = "deduplicateInputFluids", at = @At("HEAD"), cancellable = true)
    private void tenkeitech$keepFluidBacking(FluidStack[] inputs, CallbackInfoReturnable<FluidStack[]> cir) {
        if (tenkeitech$current() != null) cir.setReturnValue(inputs);
    }

    @Inject(
        method = "createParallelHelper(Lgregtech/api/util/GTRecipe;)Lcom/science/gtnl/utils/recipes/GTNLParallelHelper;",
        at = @At("RETURN"))
    private void tenkeitech$controlledParallel(GTRecipe recipe, CallbackInfoReturnable<ParallelHelper> cir) {
        TakeoverExecution execution = tenkeitech$current();
        if (execution != null) cir.getReturnValue()
            .setMaxParallel(execution.parallelLimit)
            .enableBatchMode(1)
            .setMaxParallelCalculator(
                (r, maximum, fluids, items) -> r
                    .maxParallelCalculatedByInputs(Math.min(execution.parallelLimit, maximum), fluids, items));
    }
}
