/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.gui;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.utils.serialization.ByteBufAdapters;
import com.cleanroommc.modularui.value.sync.GenericSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.tenkeitech.machine.AbstractGTTakeoverHub;

import gregtech.common.gui.modularui.hatch.base.MTEHatchBaseGui;

/** Read-only status shared with Waila; the hatch side dock supplies ME network binding. */
public final class MTEGTTakeoverHubGui extends MTEHatchBaseGui<AbstractGTTakeoverHub> {

    public MTEGTTakeoverHubGui(AbstractGTTakeoverHub hub) {
        super(hub);
    }

    @Override
    protected int getBasePanelWidth() {
        return 300;
    }

    @Override
    protected int getBasePanelHeight() {
        return 270;
    }

    @Override
    protected ParentWidget<?> createContentSection(ModularPanel panel, PanelSyncManager sync) {
        GenericSyncValue<NBTTagCompound, ?> status = GenericSyncValue.builder(NBTTagCompound.class)
            .getter(machine::displayData)
            .adapter(ByteBufAdapters.NBT)
            .copy(value -> (NBTTagCompound) value.copy())
            .build();
        sync.syncValue("takeover_status", status);
        ParentWidget<?> content = getEmptyContent().child(
            new TextWidget<>(
                IKey.dynamic(
                    () -> StatCollector.translateToLocalFormatted(
                        "tenkeitech.waila.gt_takeover.queue",
                        status.getValue()
                            .getInteger("count")))).pos(2, 0)
                                .maxWidth(282));
        content.child(
            new TextWidget<>(IKey.dynamic(() -> AbstractGTTakeoverHub.faultDisplayLine(status.getValue()))).pos(2, 112)
                .size(282, 36)
                .maxWidth(282));
        for (int index = 0; index < AbstractGTTakeoverHub.DISPLAY_TASK_LIMIT; index++) {
            final int row = index;
            IKey line = IKey.dynamic(() -> AbstractGTTakeoverHub.queueDisplayLine(status.getValue(), row));
            content.child(
                new TextWidget<>(line).textAlign(Alignment.TopLeft)
                    .pos(2, 18 + row * 30)
                    .size(282, 28)
                    .maxWidth(282)
                    .addTooltipLine(line));
        }
        return content;
    }
}
