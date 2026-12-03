/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.Collections;
import java.util.concurrent.Future;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;

import com.tenkeitech.TenkeiTech;
import com.tenkeitech.machine.AbstractGTTakeoverHub;
import com.tenkeitech.takeover.TakeoverPlanTrace.Span;

import appeng.api.config.CraftingAllow;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.ITerminalPins;
import appeng.container.implementations.ContainerCraftConfirm;
import appeng.container.implementations.ContainerCraftingTerm;
import appeng.container.implementations.CraftingCPUStatus;

/** Native AE plan rendering and packets, with submission owned by one explicitly confirmed hub order. */
public final class TakeoverCraftConfirm extends ContainerCraftConfirm {

    private final EntityPlayerMP player;
    private final AbstractGTTakeoverHub hub;
    final TakeoverTask task;
    private final IGrid grid;
    private final ContainerCraftingTerm terminal;
    private Future<ICraftingJob> displayed;

    TakeoverCraftConfirm(EntityPlayerMP player, ITerminalHost host, AbstractGTTakeoverHub hub, TakeoverTask task,
        ContainerCraftingTerm terminal) {
        super(player.inventory, host);
        this.player = player;
        this.hub = hub;
        this.task = task;
        this.grid = hub.getActionableNode()
            .getGrid();
        this.terminal = terminal;
        setItemToCraft(
            task.pattern()
                .getCondensedAEOutputs()[0]);
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        long started = System.nanoTime();
        try {
            if (player != this.player || !super.canInteractWith(player) || !hub.canViewPlan(player, grid, task))
                return false;
            return TakeoverNetwork.validTerminal(terminal, terminal.getNetworkNode(), this.player);
        } finally {
            task.trace.record(Span.ACCESS, started);
        }
    }

    @Override
    public boolean cpuMatches(CraftingCPUStatus cpu) {
        if (result != null && cpu.getServerCluster() != null && !result.supportsCPUCluster(cpu.getServerCluster()))
            return false;
        // A hub requester has its own link; it cannot merge into another standalone player's job.
        return cpu.allowMode() != CraftingAllow.ONLY_NONPLAYER && !cpu.isBusy()
            && getUsedBytes() > 0
            && cpu.getStorage() >= getUsedBytes();
    }

    @Override
    public void setJob(Future<ICraftingJob> job) {
        // AE clears its completed future with setJob(null); the hub must retain the displayed plan identity.
        if (job != null && job != displayed && task.state == TakeoverTask.State.PLANNING) {
            if (task.future != null && task.future != job) task.future.cancel(true);
            task.future = job;
            displayed = job;
            task.calculationStarted = player.worldObj.getTotalWorldTime();
        }
        super.setJob(job);
    }

    public boolean hasStartedCalculation() {
        return displayed != null;
    }

    public ICraftingJob currentResult() {
        return result;
    }

    @Override
    public void detectAndSendChanges() {
        try {
            if (!canInteractWith(player)) {
                task.trace.finish("container-invalid");
                setValidContainer(false);
                return;
            }
            hub.updatePreview(task, getActionSource());
            if (displayed != null && displayed != task.future) {
                task.trace.finish("displayed-plan-invalidated");
                setValidContainer(false);
                return;
            }
            if (task.future != null && displayed == null) {
                displayed = task.future;
                setJob(displayed);
            }
            setAutoStart(false);
            setAutoStartAndFollow(false);
            long sync = System.nanoTime();
            try {
                super.detectAndSendChanges();
            } finally {
                task.trace.record(Span.NATIVE_SYNC, sync);
            }
            if (result != null) task.trace.ready(
                result.getClass()
                    .getName(),
                isSimulation(),
                getUsedBytes());
        } finally {
            task.trace.progress(player.worldObj.getTotalWorldTime());
        }
    }

    @Override
    public void startJob(boolean followCraft) {
        if (hub.rejectUnhealthy(player)) return;
        if (!canInteractWith(player) || displayed != task.future) {
            TakeoverNetwork.notice(player, "plan_changed");
            return;
        }
        if (result == null || isSimulation()) {
            TakeoverNetwork.notice(player, "resources");
            return;
        }
        CraftingCPUStatus selected = cpuTable.getSelectedCPU();
        if (selected != null && !cpuMatches(selected)) {
            TakeoverNetwork.notice(player, "cpu_unavailable");
            return;
        }
        boolean submitted;
        long started = System.nanoTime();
        try {
            submitted = hub.submitPreview(
                task,
                result,
                selected == null ? null : selected.getServerCluster(),
                getActionSource(),
                followCraft);
        } catch (RuntimeException e) {
            TenkeiTech.LOG.error("[GTTakeover] Start failed for {}", task.id, e);
            TakeoverNetwork.notice(player, "resources");
            return;
        } finally {
            task.trace.record(Span.SUBMIT, started);
        }
        if (!submitted) return; // submitPreview already sent the specific, client-localized reason.
        task.trace.finish("submitted");
        try {
            if (getTarget() instanceof ITerminalPins host && host.getPinsHandler(player) != null) {
                host.getPinsHandler(player)
                    .addItemsToPins(Collections.singletonList(getItemToCraft()));
                host.getPinsHandler(player)
                    .update(true);
            }
        } catch (RuntimeException e) {
            TenkeiTech.LOG.warn("[GTTakeover] Could not update terminal crafting pins", e);
        }
        player.addChatMessage(new ChatComponentTranslation("tenkeitech.gui.gt_takeover.queued"));
        switchToOriginalGUI();
    }

    @Override
    public void optimizePatterns() {
        // Optimization can replace task-specific patterns. This preview always represents one original recipe.
    }

    @Override
    public void onContainerClosed(EntityPlayer player) {
        try {
            super.onContainerClosed(player);
        } finally {
            hub.closePreview(task);
        }
    }
}
