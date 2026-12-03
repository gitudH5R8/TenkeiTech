/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

import appeng.api.AEApi;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;

/** Exact non-circuit catalyst identities; one real item or mB is shared throughout an order. */
public final class TakeoverCatalysts {

    public static final int MAX_TYPES = 64;

    private TakeoverCatalysts() {}

    public static List<IAEStack<?>> forOrder(TakeoverOrder order) {
        List<IAEStack<?>> result = new ArrayList<>();
        for (NBTTagCompound key : order.patterns.values()) {
            for (IAEStack<?> catalyst : forRecipe(TakeoverRecipes.find(key))) {
                addUnique(result, catalyst);
                if (result.size() > MAX_TYPES) throw new TakeoverPlanner.Failure("pattern_limit", MAX_TYPES);
            }
        }
        return result;
    }

    public static List<IAEStack<?>> forRecipe(GTRecipe recipe) {
        if (recipe == null) throw new TakeoverPlanner.Failure("recipe_changed");
        List<IAEStack<?>> result = new ArrayList<>();
        for (ItemStack item : recipe.mInputs)
            if (item != null && item.stackSize == 0 && !GTUtility.isAnyIntegratedCircuit(item)) {
                ItemStack one = item.copy();
                one.stackSize = 1;
                addUnique(
                    result,
                    AEApi.instance()
                        .storage()
                        .createItemStack(one));
            }
        for (FluidStack fluid : recipe.mFluidInputs) if (fluid != null && fluid.amount == 0) {
            FluidStack one = fluid.copy();
            one.amount = 1;
            addUnique(
                result,
                AEApi.instance()
                    .storage()
                    .createFluidStack(one));
        }
        return result;
    }

    public static IAEStack<?> find(List<IAEStack<?>> stacks, IAEStack<?> wanted) {
        for (IAEStack<?> stack : stacks) if (stack.getStackSize() >= 1 && stack.isSameType(wanted)) return stack;
        return null;
    }

    public static String displayName(IAEStack<?> stack) {
        if (stack instanceof IAEItemStack item) return item.getItemStack()
            .getDisplayName();
        return ((IAEFluidStack) stack).getFluidStack()
            .getLocalizedName();
    }

    private static void addUnique(List<IAEStack<?>> stacks, IAEStack<?> catalyst) {
        if (find(stacks, catalyst) == null) stacks.add(catalyst);
    }
}
