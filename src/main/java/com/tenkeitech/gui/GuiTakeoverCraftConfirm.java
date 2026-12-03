/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.gui;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.world.World;

import com.tenkeitech.takeover.TakeoverPlanGui;

import appeng.api.storage.ITerminalHost;
import appeng.client.gui.implementations.GuiCraftConfirm;
import appeng.container.implementations.ContainerCraftConfirm;
import appeng.core.sync.GuiBridge;

/** Native AE confirmation UI; hub patterns are deliberately excluded from pattern optimization. */
public final class GuiTakeoverCraftConfirm extends GuiCraftConfirm {

    private GuiTakeoverCraftConfirm(InventoryPlayer inventory, ITerminalHost host) {
        super(inventory, host);
    }

    public static Object create(int id, EntityPlayer player, World world, int x, int y, int z) {
        Object screen = GuiBridge.GUI_CRAFTING_CONFIRM
            .getClientGuiElement(TakeoverPlanGui.terminalId(id), player, world, x, y, z);
        if (!(screen instanceof GuiCraftConfirm confirm)
            || !(confirm.inventorySlots instanceof ContainerCraftConfirm container)
            || !(container.getTarget() instanceof ITerminalHost terminal)) return null;
        return new GuiTakeoverCraftConfirm(player.inventory, terminal);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        ((ContainerCraftConfirm) inventorySlots).isAllowedToRunPatternOptimization = false;
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
