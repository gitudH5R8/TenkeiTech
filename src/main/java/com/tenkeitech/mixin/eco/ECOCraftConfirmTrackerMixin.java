/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.mixin.eco;

import java.util.function.Supplier;

import net.minecraft.entity.player.EntityPlayerMP;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tenkeitech.takeover.TakeoverCraftConfirm;
import com.tenkeitech.takeover.TakeoverNetwork;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.platform.ae2.crafting.confirm.ECOCraftConfirmTracker", remap = false)
public abstract class ECOCraftConfirmTrackerMixin {

    @Shadow
    public static boolean isCurrentReport(EntityPlayerMP player, int windowId, long version, Object result) {
        throw new AssertionError();
    }

    @WrapOperation(
        method = "update",
        at = @At(
            value = "INVOKE",
            target = "Lcn/dancingsnow/neoecoae/platform/ae2/crafting/confirm/ECOCraftConfirmSession;planningFailed(Ljava/util/function/Supplier;)V"),
        require = 1)
    private static void tenkeitech$waitForTakeoverCalculation(@Coerce Object session, Supplier<String> message,
        Operation<Void> original, EntityPlayerMP player, @Coerce Object tracked) {
        if (player != null && player.openContainer instanceof TakeoverCraftConfirm takeover
            && !takeover.hasStartedCalculation()) return;
        original.call(session, message);
    }

    @Inject(method = "start", at = @At("HEAD"), cancellable = true)
    private static void tenkeitech$startTakeover(EntityPlayerMP player, int windowId, boolean forced, boolean follow,
        long reportVersion, CallbackInfo ci) {
        if (player != null && player.openContainer instanceof TakeoverCraftConfirm takeover
            && takeover.windowId == windowId) {
            ci.cancel();
            if (forced) {
                TakeoverNetwork.notice(player, "resources");
                return;
            }
            if (!isCurrentReport(player, windowId, reportVersion, takeover.currentResult())) {
                TakeoverNetwork.notice(player, "plan_changed");
                return;
            }
            takeover.startJob(follow);
        }
    }

    @Inject(method = "startBigOrder", at = @At("HEAD"), cancellable = true)
    private static void tenkeitech$rejectTakeoverBigOrder(EntityPlayerMP player, int windowId, boolean forced,
        long reportVersion, CallbackInfo ci) {
        if (player != null && player.openContainer instanceof TakeoverCraftConfirm takeover
            && takeover.windowId == windowId) {
            ci.cancel();
            TakeoverNetwork.notice(player, "rejected");
        }
    }
}
