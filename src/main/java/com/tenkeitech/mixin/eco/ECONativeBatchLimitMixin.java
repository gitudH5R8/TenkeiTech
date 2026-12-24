/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.mixin.eco;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import com.tenkeitech.integration.quantum.QuantumBatchDispatch;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.platform.ae2.crafting.ECONativeBatchDispatch", remap = false)
public abstract class ECONativeBatchLimitMixin {

    @ModifyConstant(method = "copyLimit", constant = @Constant(longValue = 16_384L), require = 1, allow = 1)
    private static long tenkeitech$directCopyLimit(long original) {
        return QuantumBatchDispatch.copyLimit(original);
    }
}
