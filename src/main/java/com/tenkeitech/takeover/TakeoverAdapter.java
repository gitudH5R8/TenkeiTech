/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;

/** Deliberately small extension point: each additional machine family must be reviewed explicitly. */
public interface TakeoverAdapter {

    String id();

    RecipeMap<?> map();

    boolean supports(GTRecipe recipe);
}
