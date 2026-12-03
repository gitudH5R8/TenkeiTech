/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.tenkeitech.machine.AbstractGTTakeoverHub;
import com.tenkeitech.machine.MTEGTFullTakeoverHub;

import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.util.GTRecipe;
import gregtech.common.tileentities.machines.IDualInputInventory;

/** One final checkRecipe transaction; GT can freely consume its disposable copies. */
public final class TakeoverExecution implements IDualInputInventory {

    private static final ThreadLocal<Scope> CHECK = new ThreadLocal<>();
    public final AbstractGTTakeoverHub hub;
    public final MTEMultiBlockBase controller;
    public final TakeoverTask task;
    public final ItemStack[] items;
    public final FluidStack[] fluids;
    public int parallelLimit = 1;
    public int executedCrafts = 1;
    private final List<IAEStack<?>> itemMaterials = new ArrayList<>();
    private final List<IAEStack<?>> fluidMaterials = new ArrayList<>();
    private final List<Integer> itemAmounts = new ArrayList<>();
    private final List<Integer> fluidAmounts = new ArrayList<>();

    public TakeoverExecution(AbstractGTTakeoverHub hub, MTEMultiBlockBase controller, TakeoverTask task) {
        this.hub = hub;
        this.controller = controller;
        this.task = task;
        List<ItemStack> itemInputs = new ArrayList<>();
        List<FluidStack> fluidInputs = new ArrayList<>();
        List<IAEStack<?>> realMaterials = new ArrayList<>(task.inputs);
        realMaterials.addAll(hub.stepCatalysts(task));
        int materialIndex = 0;
        for (IAEStack<?> s : realMaterials) {
            int amount = materialIndex++ < task.inputs.size() ? (int) s.getStackSize() : 1;
            if (s instanceof IAEItemStack i) {
                ItemStack item = i.getItemStack()
                    .copy();
                item.stackSize = amount;
                itemInputs.add(item);
                itemMaterials.add(s);
                itemAmounts.add(amount);
            } else if (s instanceof IAEFluidStack f) {
                FluidStack fluid = f.getFluidStack()
                    .copy();
                fluid.amount = amount;
                fluidInputs.add(fluid);
                fluidMaterials.add(s);
                fluidAmounts.add(amount);
            }
        }
        GTRecipe recipe = TakeoverRecipes.find(task.recipe);
        for (ItemStack s : recipe.mInputs)
            if (s != null && s.stackSize == 0 && gregtech.api.util.GTUtility.isAnyIntegratedCircuit(s)) {
                ItemStack catalyst = s.copy();
                catalyst.stackSize = 1;
                itemInputs.add(catalyst);
            }
        items = itemInputs.toArray(new ItemStack[0]);
        fluids = fluidInputs.toArray(new FluidStack[0]);
    }

    public boolean isEmpty() {
        return false;
    }

    public ItemStack[] getItemInputs() {
        Scope scope = CHECK.get();
        if (scope != null && scope.controller == controller) scope.offered = this;
        return items;
    }

    public FluidStack[] getFluidInputs() {
        return fluids;
    }

    public void commit() {
        for (int i = 0; i < itemMaterials.size(); i++) itemMaterials.get(i)
            .decStackSize(itemAmounts.get(i) - Math.max(0, items[i].stackSize));
        for (int i = 0; i < fluidMaterials.size(); i++) fluidMaterials.get(i)
            .decStackSize(fluidAmounts.get(i) - Math.max(0, fluids[i].amount));
        task.inputs.removeIf(s -> s.getStackSize() == 0);
        TakeoverOrder order = hub.owner(task.id);
        if (order != null) order.borrowed.removeIf(s -> s.getStackSize() == 0);
    }

    public int remainingCrafts() {
        return task instanceof ExecutionStep step ? step.remainingCrafts : 1;
    }

    /** Validate the actual helper result and every consumed stack before the outer transaction commits. */
    public boolean captureExecuted(int crafts) {
        if (crafts < 1 || crafts > parallelLimit || crafts > remainingCrafts()) return false;
        List<IAEStack<?>> consumed = new ArrayList<>();
        for (int i = 0; i < itemMaterials.size(); i++) {
            long amount = (long) itemAmounts.get(i) - items[i].stackSize;
            if (amount < 0 || items[i].stackSize < 0) return false;
            if (amount > 0) consumed.add(
                itemMaterials.get(i)
                    .copy()
                    .setStackSize(amount));
        }
        for (int i = 0; i < fluidMaterials.size(); i++) {
            long amount = (long) fluidAmounts.get(i) - fluids[i].amount;
            if (amount < 0 || fluids[i].amount < 0) return false;
            if (amount > 0) consumed.add(
                fluidMaterials.get(i)
                    .copy()
                    .setStackSize(amount));
        }
        for (IAEStack<?> required : task.pattern()
            .getCondensedAEInputs()) {
            long amount = 0;
            for (IAEStack<?> input : consumed) if (input.isSameType(required)) amount += input.getStackSize();
            if (amount != required.getStackSize() * crafts) return false;
            consumed.removeIf(input -> input.isSameType(required));
        }
        if (!consumed.isEmpty()) return false;
        executedCrafts = crafts;
        return true;
    }

    public static final class Scope {

        public final MTEMultiBlockBase controller;
        public final boolean exclusive;
        public final MTEGTFullTakeoverHub full;
        public TakeoverExecution offered;
        public TakeoverExecution succeeded;
        public boolean foreignSucceeded;

        public Scope(MTEMultiBlockBase controller) {
            this.controller = controller;
            List<MTEGTFullTakeoverHub> hubs = TakeoverStructure.fullHubs(controller);
            this.exclusive = !hubs.isEmpty();
            this.full = hubs.size() == 1 ? hubs.get(0) : null;
        }
    }

    public static Scope begin(MTEMultiBlockBase controller) {
        Scope scope = new Scope(controller);
        CHECK.set(scope);
        return scope;
    }

    public static void end() {
        CHECK.remove();
    }

    public static Scope scope() {
        return CHECK.get();
    }

    public static boolean checking(MTEMultiBlockBase c) {
        return CHECK.get() != null && CHECK.get().controller == c;
    }

    public static boolean fullClaimed(MTEMultiBlockBase c) {
        return !TakeoverStructure.fullHubs(c)
            .isEmpty();
    }

    public static TakeoverExecution forInputs(ItemStack[] items, FluidStack[] fluids) {
        Scope scope = CHECK.get();
        if (scope == null || scope.offered == null) return null;
        TakeoverExecution e = scope.offered;
        if (fluids == e.fluids) return e;
        if (items != null) for (ItemStack a : items) for (ItemStack b : e.items) if (a == b) return e;
        return null;
    }
}
