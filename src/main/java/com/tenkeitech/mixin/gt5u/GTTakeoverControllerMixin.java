/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.mixin.gt5u;

import java.util.List;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tenkeitech.takeover.TakeoverController;
import com.tenkeitech.takeover.TakeoverExecution;
import com.tenkeitech.takeover.TakeoverStructure;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;

@Mixin(value = MTEMultiBlockBase.class, remap = false)
public abstract class GTTakeoverControllerMixin implements TakeoverController {

    @Shadow
    @Final
    protected ProcessingLogic processingLogic;

    public boolean tenkeitech$hasProcessingLogic() {
        return processingLogic != null;
    }

    @WrapOperation(
        method = "checkStructure",
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/api/metatileentity/implementations/MTEMultiBlockBase;checkMachine(Lgregtech/api/interfaces/tileentity/IGregTechTileEntity;Lnet/minecraft/item/ItemStack;Ljava/util/List;)V"))
    private void tenkeitech$exclusiveStructure(MTEMultiBlockBase controller, IGregTechTileEntity tile, ItemStack stack,
        List<StructureError> errors, Operation<Void> original) {
        original.call(controller, tile, stack, errors);
        // Join the native errors before GT sets mMachine and synchronizes its controller GUI.
        String failure = TakeoverStructure.inspect(controller);
        if (!failure.isEmpty()) errors.add(StructureErrors.of("tenkeitech.gui.gt_takeover." + failure));
    }

    @WrapMethod(method = "checkRecipe()Z")
    private boolean tenkeitech$transaction(Operation<Boolean> original) {
        MTEMultiBlockBase c = (MTEMultiBlockBase) (Object) this;
        TakeoverExecution.Scope scope = TakeoverExecution.begin(c);
        try {
            if (scope.exclusive && scope.full == null) return tenkeitech$idleResult(c);
            if (scope.full != null && (processingLogic == null || scope.full.ready(c) == null))
                return tenkeitech$idleResult(c);
            boolean success = original.call();
            if (success && scope.full != null && scope.succeeded == null) {
                // An unsupported process override must never publish outputs without a matching material commit.
                scope.full.quarantineUntrackedProcessing(c);
                c.stopMachine(gregtech.api.util.shutdown.ShutDownReasonRegistry.CRITICAL_NONE);
                return false;
            }
            if (success && scope.succeeded != null) scope.succeeded.hub.started(scope.succeeded.task, scope.succeeded);
            return success;
        } catch (RuntimeException failure) {
            if (scope.full == null) throw failure;
            scope.full.quarantineUntrackedProcessing(c);
            c.stopMachine(gregtech.api.util.shutdown.ShutDownReasonRegistry.CRITICAL_NONE);
            return false;
        } finally {
            TakeoverExecution.end();
        }
    }

    @Unique
    private boolean tenkeitech$idleResult(MTEMultiBlockBase controller) {
        // The short-circuit bypasses GT's native result assignment. Clear a stale success only after actual progress
        // has ended; retain a running machine's success and useful failures such as insufficient voltage.
        if (controller.mMaxProgresstime <= 0 && controller.getCheckRecipeResult()
            .wasSuccessful()) controller.setCheckRecipeResult(CheckRecipeResultRegistry.NO_RECIPE);
        return false;
    }

    @Inject(method = "setMachineMode", at = @At("HEAD"), cancellable = true)
    private void tenkeitech$lockMode(int mode, CallbackInfo ci) {
        if (com.tenkeitech.patternmode.MachineModeProbe.isProbing()) return;
        MTEMultiBlockBase c = (MTEMultiBlockBase) (Object) this;
        if (mode != c.getMachineMode() && TakeoverStructure.lockMode(c)) {
            ci.cancel();
            IGregTechTileEntity tile = c.getBaseMetaTileEntity();
            if (tile != null && tile.isServerSide()) {
                net.minecraft.entity.player.EntityPlayer player = tile.getWorld()
                    .getClosestPlayer(tile.getXCoord() + .5, tile.getYCoord() + .5, tile.getZCoord() + .5, 8);
                if (player != null)
                    gregtech.api.util.GTUtility.sendChatTrans(player, "tenkeitech.gui.gt_takeover.mode_locked");
            }
        }
    }
}
