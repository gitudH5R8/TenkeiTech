/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import com.glodblock.github.util.FluidPatternDetails;
import com.tenkeitech.ModItems;

import appeng.api.AEApi;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import gregtech.api.util.GTRecipe;

public final class TakeoverPattern implements ICraftingPatternDetails {

    private static IAEStack<?>[] copy(IAEStack<?>[] source) {
        if (source == null) return new IAEStack<?>[0];
        IAEStack<?>[] out = new IAEStack<?>[source.length];
        for (int i = 0; i < source.length; i++) out[i] = source[i] == null ? null : source[i].copy();
        return out;
    }

    private static IAEItemStack[] copy(IAEItemStack[] source) {
        if (source == null) return new IAEItemStack[0];
        IAEItemStack[] out = new IAEItemStack[source.length];
        for (int i = 0; i < source.length; i++) out[i] = source[i] == null ? null : source[i].copy();
        return out;
    }

    public final String task;
    public final String step;
    private final FluidPatternDetails delegate;
    private final ItemStack pattern;

    public TakeoverPattern(String task, NBTTagCompound key) {
        this(task, task, key);
    }

    public TakeoverPattern(String task, String step, NBTTagCompound key) {
        this.task = task;
        this.step = step;
        GTRecipe recipe = TakeoverRecipes.find(key);
        if (recipe == null) throw new IllegalArgumentException("Recipe changed or ambiguous");
        pattern = stack(task, step, key);
        delegate = new FluidPatternDetails(pattern);
        List<IAEStack<?>> inputs = new ArrayList<>();
        for (ItemStack item : recipe.mInputs) if (item != null && item.stackSize > 0) inputs.add(
            AEApi.instance()
                .storage()
                .createItemStack(item.copy()));
        for (net.minecraftforge.fluids.FluidStack fluid : recipe.mFluidInputs)
            if (fluid != null && fluid.amount > 0) inputs.add(
                AEApi.instance()
                    .storage()
                    .createFluidStack(fluid.copy()));
        if (!delegate.setInputs(inputs.toArray(new IAEStack<?>[0])) || !delegate.setOutputs(
            new IAEStack<?>[] { AEApi.instance()
                .storage()
                .createItemStack(recipe.mOutputs[0].copy()) }))
            throw new IllegalArgumentException("Invalid pattern");
    }

    private static ItemStack stack(String task, String step, NBTTagCompound key) {
        ItemStack s = new ItemStack(ModItems.GT_TAKEOVER_PATTERN);
        NBTTagCompound n = new NBTTagCompound();
        n.setString("task", task);
        n.setString("step", step);
        n.setTag("recipe", key.copy());
        s.setTagCompound(n);
        return s;
    }

    public static TakeoverPattern read(ItemStack s) {
        if (s == null || s.getItemDamage() != 0 || !s.hasTagCompound()) return null;
        try {
            UUID.fromString(
                s.getTagCompound()
                    .getString("task"));
            UUID.fromString(
                s.getTagCompound()
                    .getString("step"));
            return new TakeoverPattern(
                s.getTagCompound()
                    .getString("task"),
                s.getTagCompound()
                    .getString("step"),
                s.getTagCompound()
                    .getCompoundTag("recipe"));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public ItemStack getPattern() {
        return pattern.copy();
    }

    public boolean isValidItemForSlot(int slot, ItemStack stack, World world) {
        return false;
    }

    public boolean isCraftable() {
        return false;
    }

    public IAEStack<?>[] getAEInputs() {
        return copy(delegate.getAEInputs());
    }

    public IAEItemStack[] getInputs() {
        return copy(delegate.getInputs());
    }

    public IAEStack<?>[] getCondensedAEInputs() {
        return copy(delegate.getCondensedAEInputs());
    }

    public IAEItemStack[] getCondensedInputs() {
        return copy(delegate.getCondensedInputs());
    }

    public IAEStack<?>[] getAEOutputs() {
        return copy(delegate.getAEOutputs());
    }

    public IAEItemStack[] getOutputs() {
        return copy(delegate.getOutputs());
    }

    public IAEStack<?>[] getCondensedAEOutputs() {
        return copy(delegate.getCondensedAEOutputs());
    }

    public IAEItemStack[] getCondensedOutputs() {
        return copy(delegate.getCondensedOutputs());
    }

    public boolean canSubstitute() {
        return false;
    }

    public boolean canBeSubstitute() {
        return false;
    }

    public ItemStack getOutput(InventoryCrafting inventory, World world) {
        return null;
    }

    public int getPriority() {
        // Avoid MIN_VALUE: the pinned AE comparator subtracts priorities using int arithmetic.
        return -1;
    }

    public void setPriority(int priority) {
        // This temporary pattern has a fixed priority; routing decides whether it is published at all.
    }

    public boolean isInputOnly() {
        return false;
    }

    public UUID getInputOnlyUuid() {
        return null;
    }

    public boolean equals(Object other) {
        return other instanceof TakeoverPattern p && task.equals(p.task) && step.equals(p.step);
    }

    public int hashCode() {
        return 31 * task.hashCode() + step.hashCode();
    }
}
