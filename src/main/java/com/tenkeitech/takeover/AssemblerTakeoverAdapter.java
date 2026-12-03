/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;

public final class AssemblerTakeoverAdapter implements TakeoverAdapter {

    public String id() {
        return "assembler";
    }

    public RecipeMap<?> map() {
        return RecipeMaps.assemblerRecipes;
    }

    public boolean supports(GTRecipe r) {
        if (r == null || !r.mEnabled
            || r.mFakeRecipe
            || r.mDuration <= 0
            || r.mEUt <= 0
            || r.mInputs.length > 9
            || r.mOutputs.length != 1
            || r.mOutputs[0] == null
            || r.mOutputs[0].stackSize <= 0
            || r.mFluidInputs.length > 1
            || r.mFluidOutputs.length != 0
            || r.mSpecialItems != null
            || r.mAltFluidInputs != null) return false;
        for (int i = 0; i < r.mInputs.length; i++)
            if (r.mInputs[i] != null && r.getInputChance(i) != 10000) return false;
        for (int i = 0; i < r.mFluidInputs.length; i++) if (r.getFluidInputChance(i) != 10000) return false;
        return r.getOutputChance(0) == 10000;
    }
}
