/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import gregtech.api.util.GTUtility;

/** Registry identity, metadata and exact NBT, independent of quantity and runtime item IDs. */
public final class OutputKey {

    public final String value;

    public OutputKey(ItemStack item) {
        ItemStack identity = item.copy();
        identity.stackSize = 1;
        NBTTagCompound data = GTUtility.saveItem(identity);
        data.setString("id", net.minecraft.item.Item.itemRegistry.getNameForObject(identity.getItem()));
        value = TakeoverRecipes.hash(data);
    }

    public boolean equals(Object other) {
        return other instanceof OutputKey key && value.equals(key.value);
    }

    public int hashCode() {
        return value.hashCode();
    }

}
