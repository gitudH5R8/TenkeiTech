/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.function.Supplier;

import gregtech.api.recipe.check.CheckRecipeResult;

/** Shared transaction boundary for the GT and explicitly supported GTNL processing implementations. */
public interface TakeoverProcessingAccess {

    CheckRecipeResult tenkeitech$processTakeover(Supplier<CheckRecipeResult> process);

    TakeoverExecution tenkeitech$execution();
}
