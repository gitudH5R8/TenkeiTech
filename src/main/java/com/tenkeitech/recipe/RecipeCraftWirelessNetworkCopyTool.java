/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.recipe;

import java.util.Arrays;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.world.World;

import com.tenkeitech.ModItems;
import com.tenkeitech.ModMetaTileEntities;

import appeng.api.AEApi;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.ItemCraftedEvent;

/** Consumes a memory card while leaving the exact wireless core stack in the crafting grid. */
public final class RecipeCraftWirelessNetworkCopyTool extends ShapelessRecipes implements ReusableCraftingRecipe {

    public RecipeCraftWirelessNetworkCopyTool() {
        super(
            new ItemStack(ModItems.WIRELESS_NETWORK_COPY_TOOL),
            Arrays.asList(
                AEApi.instance()
                    .definitions()
                    .items()
                    .memoryCard()
                    .maybeStack(1)
                    .get(),
                ModMetaTileEntities.wirelessNetworkCore.copy()));
    }

    @Override
    public boolean matches(InventoryCrafting inventory, World world) {
        if (!super.matches(inventory, world)) return false;
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack != null && (stack.stackSize <= 0 || stack.stackSize == Integer.MAX_VALUE)) return false;
        }
        return true;
    }

    @Override
    public boolean isReusableIngredient(ItemStack ingredient) {
        ItemStack core = ModMetaTileEntities.wirelessNetworkCore;
        return ingredient != null && core != null
            && ingredient.getItem() == core.getItem()
            && ingredient.getItemDamage() == core.getItemDamage();
    }

    /** Forge fires this before SlotCrafting consumes one item from each occupied slot. */
    @SubscribeEvent
    public void onItemCrafted(ItemCraftedEvent event) {
        if (event.crafting == null || event.crafting.getItem() != ModItems.WIRELESS_NETWORK_COPY_TOOL
            || !(event.craftMatrix instanceof InventoryCrafting inventory)
            || !matches(inventory, null)) return;
        ItemStack core = ModMetaTileEntities.wirelessNetworkCore;
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack != null && stack.getItem() == core.getItem() && stack.getItemDamage() == core.getItemDamage()) {
                stack.stackSize++;
                return;
            }
        }
    }
}
