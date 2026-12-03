/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldSavedData;

import com.tenkeitech.machine.AbstractGTTakeoverHub;

/** Durable diagnostic evidence only. No automatic replay or refunds from these records. */
public final class TakeoverQuarantine extends WorldSavedData {

    private NBTTagList records = new NBTTagList();

    public TakeoverQuarantine(String name) {
        super(name);
    }

    public static void record(AbstractGTTakeoverHub hub, NBTTagCompound evidence) {
        String name = "tenkeitech_gt_takeover_quarantine";
        net.minecraft.world.World world = hub.getBaseMetaTileEntity()
            .getWorld();
        TakeoverQuarantine data = (TakeoverQuarantine) world.mapStorage.loadData(TakeoverQuarantine.class, name);
        if (data == null) {
            data = new TakeoverQuarantine(name);
            world.mapStorage.setData(name, data);
        }
        NBTTagCompound n = new NBTTagCompound();
        n.setInteger("dimension", world.provider.dimensionId);
        n.setInteger(
            "x",
            hub.getBaseMetaTileEntity()
                .getXCoord());
        n.setInteger(
            "y",
            hub.getBaseMetaTileEntity()
                .getYCoord());
        n.setInteger(
            "z",
            hub.getBaseMetaTileEntity()
                .getZCoord());
        n.setLong("time", world.getTotalWorldTime());
        n.setTag("evidence", evidence.copy());
        data.records.appendTag(n);
        data.markDirty();
    }

    public void readFromNBT(NBTTagCompound n) {
        records = n.getTagList("records", 10);
    }

    public void writeToNBT(NBTTagCompound n) {
        n.setTag("records", records);
    }
}
