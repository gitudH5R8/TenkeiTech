/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;

import com.tenkeitech.TenkeiTech;
import com.tenkeitech.machine.AbstractGTTakeoverHub;

import appeng.api.storage.ITerminalHost;
import appeng.container.ContainerOpenContext;
import appeng.container.PrimaryGui;
import appeng.container.implementations.ContainerCraftingTerm;
import appeng.core.sync.GuiBridge;
import appeng.util.Platform;

/** Reuses AE's plan screen with the original wired/wireless terminal as the access boundary. */
public final class TakeoverPlanGui {

    private static final int TERMINAL = 1024;
    private static final Map<EntityPlayer, Pending> OPENING = new WeakHashMap<>();

    private TakeoverPlanGui() {}

    public static boolean handles(int id) {
        return id >= TERMINAL && (id - TERMINAL) >> 5 == GuiBridge.GUI_CRAFTING_CONFIRM.ordinal();
    }

    public static boolean open(EntityPlayerMP player, AbstractGTTakeoverHub hub, TakeoverTask task) {
        if (!(player.openContainer instanceof ContainerCraftingTerm terminal)) return false;
        ContainerOpenContext context = terminal.getOpenContext();
        if (context == null || !(terminal.getTarget() instanceof ITerminalHost host)) return false;
        PrimaryGui back = terminal.getPrimaryGui() == null ? terminal.createPrimaryGui() : terminal.getPrimaryGui();
        TileEntity tile = context.getTile();
        int encoded = GuiBridge.GUI_CRAFTING_CONFIRM.ordinal() << 5;
        int x, y, z;
        if (tile == null) {
            encoded |= 1 << 4;
            int slot = terminal.getTargetSlotIndex();
            if (slot == Integer.MIN_VALUE) return false;
            x = Platform.itemGuiSlotOffset + slot;
            y = terminal.getSwitchAbleGuiNext();
            z = 0;
        } else {
            encoded |= context.getSide()
                .ordinal();
            x = tile.xCoord;
            y = tile.yCoord;
            z = tile.zCoord;
        }
        int id = TERMINAL + encoded;
        OPENING.put(player, new Pending(hub, task, terminal, host, context, back, id));
        try {
            player.openGui(TenkeiTech.instance, id, player.worldObj, x, y, z);
            return player.openContainer instanceof TakeoverCraftConfirm confirm && confirm.task == task;
        } finally {
            OPENING.remove(player);
        }
    }

    public static Object server(int id, EntityPlayer player) {
        Pending opening = OPENING.remove(player);
        if (opening == null || opening.id != id || !(player instanceof EntityPlayerMP mp)) return null;
        TakeoverCraftConfirm container = new TakeoverCraftConfirm(
            mp,
            opening.host,
            opening.hub,
            opening.task,
            opening.terminal);
        container.setOpenContext(opening.context);
        container.setPrimaryGui(opening.back);
        return container;
    }

    public static int terminalId(int id) {
        return id - TERMINAL;
    }

    @com.github.bsideup.jabel.Desugar
    private record Pending(AbstractGTTakeoverHub hub, TakeoverTask task, ContainerCraftingTerm terminal,
        ITerminalHost host, ContainerOpenContext context, PrimaryGui back, int id) {}

}
