/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.mixin.gt5u;

import java.util.function.Supplier;
import java.util.stream.Stream;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tenkeitech.takeover.TakeoverExecution;
import com.tenkeitech.takeover.TakeoverProcessingAccess;
import com.tenkeitech.takeover.TakeoverRecipes;

import gregtech.api.logic.ProcessingLogic;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.ParallelHelper;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;

@Mixin(value = ProcessingLogic.class, remap = false)
public abstract class GTTakeoverProcessingMixin implements TakeoverProcessingAccess {

    @Shadow
    protected gregtech.api.interfaces.tileentity.IVoidable machine;

    @Shadow
    protected ItemStack[] inputItems;
    @Shadow
    protected FluidStack[] inputFluids;
    @Shadow
    protected int maxParallel;
    @Shadow
    protected Supplier<Integer> maxParallelSupplier;
    @Shadow
    protected int batchSize;
    @Shadow
    protected boolean isRecipeLocked;
    @Shadow
    protected IDualInputInventoryWithPattern activeDualInv;

    @Shadow
    public abstract int getCurrentParallels();

    @WrapMethod(method = "process")
    private CheckRecipeResult tenkeitech$singleRun(Operation<CheckRecipeResult> original) {
        return tenkeitech$processTakeover(original::call);
    }

    public TakeoverExecution tenkeitech$execution() {
        return TakeoverExecution.forInputs(inputItems, inputFluids);
    }

    public CheckRecipeResult tenkeitech$processTakeover(Supplier<CheckRecipeResult> process) {
        TakeoverExecution.Scope scope = TakeoverExecution.scope();
        if (scope == null || machine != scope.controller) return process.get();
        // A wireless controller can call process repeatedly inside one final checkRecipe transaction.
        // Keep the first success until the outer transaction commits; later NO_RECIPE must not erase it.
        if (scope.succeeded != null) return gregtech.api.recipe.check.CheckRecipeResultRegistry.NO_RECIPE;
        ItemStack[] originalItems = inputItems;
        FluidStack[] originalFluids = inputFluids;
        TakeoverExecution e = TakeoverExecution.forInputs(inputItems, inputFluids);
        if (scope.full != null && (e == null || e.hub != scope.full)) {
            com.tenkeitech.takeover.TakeoverTask task = scope.full.ready(scope.controller);
            if (task == null) return gregtech.api.recipe.check.CheckRecipeResultRegistry.NO_RECIPE;
            e = new TakeoverExecution(scope.full, scope.controller, task);
            inputItems = e.getItemInputs();
            inputFluids = e.getFluidInputs();
        }
        if (e == null) {
            CheckRecipeResult result = process.get();
            if (result.wasSuccessful()) scope.foreignSucceeded = true;
            return result;
        }
        if (scope.foreignSucceeded) return gregtech.api.recipe.check.CheckRecipeResultRegistry.NO_RECIPE;
        int oldParallel = maxParallel, oldBatch = batchSize;
        Supplier<Integer> oldSupplier = maxParallelSupplier;
        boolean oldLocked = isRecipeLocked;
        IDualInputInventoryWithPattern oldInv = activeDualInv;
        try {
            int nativeParallel = oldSupplier == null ? oldParallel : oldSupplier.get();
            if (nativeParallel < 1) return gregtech.api.recipe.check.CheckRecipeResultRegistry.NO_RECIPE;
            e.parallelLimit = Math.min(nativeParallel, e.remainingCrafts());
            maxParallel = e.parallelLimit;
            final int limit = e.parallelLimit;
            maxParallelSupplier = () -> limit;
            batchSize = 1;
            isRecipeLocked = false;
            activeDualInv = null;
            CheckRecipeResult result = process.get();
            if (result.wasSuccessful()) {
                if (!e.captureExecuted(getCurrentParallels())) {
                    e.hub.quarantineUntrackedProcessing(scope.controller);
                    throw new IllegalStateException(
                        "Takeover parallel consumption did not match its real input ledger");
                }
                scope.succeeded = e;
            }
            return result;
        } finally {
            maxParallel = oldParallel;
            maxParallelSupplier = oldSupplier;
            batchSize = oldBatch;
            isRecipeLocked = oldLocked;
            activeDualInv = oldInv;
            inputItems = originalItems;
            inputFluids = originalFluids;
            scope.offered = null;
        }
    }

    @WrapOperation(
        method = "process",
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/api/logic/ProcessingLogic;findRecipeMatches(Lgregtech/api/recipe/RecipeMap;)Ljava/util/stream/Stream;"))
    private Stream<GTRecipe> tenkeitech$selectedRecipe(ProcessingLogic logic, RecipeMap<?> map,
        Operation<Stream<GTRecipe>> original) {
        TakeoverExecution e = TakeoverExecution.forInputs(inputItems, inputFluids);
        if (e != null) {
            GTRecipe recipe = TakeoverRecipes.find(e.task.recipe);
            return recipe == null ? Stream.empty() : Stream.of(recipe);
        }
        return original.call(logic, map);
    }

    @WrapOperation(
        method = "process",
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/api/logic/ProcessingLogic;prepareCatalyst([Lnet/minecraft/item/ItemStack;)[Lnet/minecraft/item/ItemStack;"))
    private ItemStack[] tenkeitech$privateCatalysts(ProcessingLogic logic, ItemStack[] inputs,
        Operation<ItemStack[]> original) {
        TakeoverExecution e = TakeoverExecution.forInputs(inputItems, inputFluids);
        return e != null ? inputs : original.call(logic, inputs);
    }

    @WrapOperation(
        method = "validateAndCalculateRecipe",
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/api/logic/ProcessingLogic;createParallelHelper(Lgregtech/api/util/GTRecipe;)Lgregtech/api/util/ParallelHelper;"))
    private ParallelHelper tenkeitech$controlledParallel(ProcessingLogic logic, GTRecipe recipe,
        Operation<ParallelHelper> original) {
        ParallelHelper helper = original.call(logic, recipe);
        TakeoverExecution e = TakeoverExecution.forInputs(inputItems, inputFluids);
        if (e != null) helper.setMaxParallel(e.parallelLimit)
            .enableBatchMode(1)
            // Sub-tick overclocks can expand maxParallel again inside build(). Cap the actual input calculation too.
            .setMaxParallelCalculator(
                (r, maximum, fluids, items) -> r
                    .maxParallelCalculatedByInputs(Math.min(e.parallelLimit, maximum), fluids, items));
        return helper;
    }
}
