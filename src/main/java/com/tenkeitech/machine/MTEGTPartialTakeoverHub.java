/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.machine;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Iterator;

import net.minecraft.entity.player.EntityPlayer;

import com.tenkeitech.patternmode.MachineModeProbe;
import com.tenkeitech.patternmode.SuperPatternModeBuffer;
import com.tenkeitech.takeover.ExecutionStep;
import com.tenkeitech.takeover.TakeoverExecution;
import com.tenkeitech.takeover.TakeoverNetwork;
import com.tenkeitech.takeover.TakeoverOrder;
import com.tenkeitech.takeover.TakeoverPlanner;
import com.tenkeitech.takeover.TakeoverRecipes;
import com.tenkeitech.takeover.TakeoverTask;
import com.tenkeitech.takeover.TakeoverTask.State;

import appeng.api.networking.IGrid;
import appeng.me.GridAccessException;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTSplit;
import gregtech.common.tileentities.machines.IDualInputInventory;
import gregtech.common.tileentities.machines.IHatchWatcher;

@IMetaTileEntity.SkipGenerateDescription
public final class MTEGTPartialTakeoverHub extends AbstractGTTakeoverHub {

    private long modeReadyAt;
    private WeakReference<MTEMultiBlockBase> inspectedController = new WeakReference<>(null);
    private int inspectedMode;
    private MachineModeProbe.Result inspectedResult;

    public MTEGTPartialTakeoverHub(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    public MTEGTPartialTakeoverHub(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, description, textures);
    }

    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MTEGTPartialTakeoverHub(mName, mTier, mDescriptionArray, mTextures);
    }

    public boolean isFullTakeover() {
        return false;
    }

    public String[] getDescription() {
        return GTSplit.splitLocalizedFormatted(
            "tenkeitech.machine.gt_partial_takeover.desc",
            gregtech.api.enums.GTValues.TIER_COLORS[mTier] + gregtech.api.enums.GTValues.VN[mTier]);
    }

    @Override
    public void addWatcher(IHatchWatcher watcher) {
        super.addWatcher(watcher);
        invalidateInspection();
    }

    @Override
    public void removeWatcher(IHatchWatcher watcher) {
        super.removeWatcher(watcher);
        invalidateInspection();
    }

    private void invalidateInspection() {
        inspectedController.clear();
        inspectedResult = null;
    }

    private void inspectModeIfIdle(MTEMultiBlockBase controller) {
        if (controller == null) {
            invalidateInspection();
            return;
        }
        if (!isActive() || !SuperPatternModeBuffer.batch(controller)
            .canInspectModes()) return;
        try {
            int mode = controller.getMachineMode();
            if (inspectedController.get() != controller || inspectedResult == null || inspectedMode != mode) {
                inspectedController = new WeakReference<>(controller);
                inspectedMode = mode;
                inspectedResult = MachineModeProbe.inspect(controller, TakeoverRecipes.ASSEMBLER.map().unlocalizedName);
            }
        } catch (RuntimeException unavailable) {
            invalidateInspection();
        }
    }

    @Override
    public boolean rejectUnhealthy(EntityPlayer player) {
        inspectModeIfIdle(controller());
        return super.rejectUnhealthy(player);
    }

    @Override
    public String healthError() {
        String common = super.healthError();
        if (!common.isEmpty()) return common;
        MTEMultiBlockBase controller = controller();
        try {
            if (MachineModeProbe.matches(controller, TakeoverRecipes.ASSEMBLER.map().unlocalizedName)) return "";
            if (!controller.supportsMachineModeSwitch()) return "assembler_mode";
            if (inspectedController.get() == controller && inspectedMode == controller.getMachineMode()
                && inspectedResult != null
                && inspectedResult != MachineModeProbe.Result.ALREADY_MATCHED
                && inspectedResult != MachineModeProbe.Result.UNIQUE_MATCH) return "assembler_mode";
        } catch (RuntimeException unavailable) {
            return "assembler_mode";
        }
        // Busy machines defer an unknown capability check until the safe idle boundary.
        return "";
    }

    public TakeoverTask ready(MTEMultiBlockBase c) {
        TakeoverExecution.Scope scope = TakeoverExecution.scope();
        if (scope != null && scope.controller == c && (scope.succeeded != null || scope.foreignSucceeded)) return null;
        if (c == null || !isActive()
            || controller() != c
            || !c.mMachine
            || !c.isAllowedToWork()
            || c.mMaxProgresstime > 0) return null;
        for (TakeoverTask task : tasks) if (task.state == State.QUARANTINED) return null;
        if (!MachineModeProbe.matches(c, TakeoverRecipes.ASSEMBLER.map().unlocalizedName)) return null;
        if (getBaseMetaTileEntity().getWorld()
            .getTotalWorldTime() < modeReadyAt) return null;
        for (TakeoverOrder order : tasks) if (isLiveOrder(order)) {
            for (ExecutionStep step : order.steps) {
                if (step.state != State.READY || step.remainingCrafts <= 0) continue;
                GTRecipe recipe = TakeoverRecipes.find(step.recipe);
                if (recipe == null) continue;
                try {
                    TakeoverPlanner check = new TakeoverPlanner(
                        getProxy(),
                        machineSource(),
                        null,
                        recipePreferences,
                        c,
                        order);
                    check.checkVoltage(recipe);
                    if (!hasReservedCatalysts(order, recipe)) {
                        fail(order, "missing_catalyst");
                        return null;
                    }
                    return step;
                } catch (TakeoverPlanner.Failure failure) {
                    failure.notifyPlayer(order.previewPlayer);
                    fail(order, failure.key);
                    return null;
                }
            }
        }
        return null;
    }

    private boolean hasReady() {
        for (TakeoverOrder order : tasks) if (isLiveOrder(order)) for (ExecutionStep step : order.steps)
            if (step.state == State.READY && step.remainingCrafts > 0) return true;
        return false;
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long timer) {
        super.onPostTick(tile, timer);
        if (tile.isServerSide() && modeReadyAt > 0
            && tile.getWorld()
                .getTotalWorldTime() >= modeReadyAt) {
            modeReadyAt = 0;
            notifyWatchers();
        }
    }

    protected boolean resolveRoute(TakeoverTask task, IGrid grid) throws GridAccessException {
        if (TakeoverNetwork.onlineFullCount(grid) != 0) return false;
        return resolveOrderRoute(task, grid);
    }

    public Iterator<? extends IDualInputInventory> inventories() {
        TakeoverExecution.Scope scope = TakeoverExecution.scope();
        if (scope != null && (scope.succeeded != null || scope.foreignSucceeded)) return Collections.emptyIterator();
        if (scope != null && scope.full != null) return Collections.emptyIterator();
        MTEMultiBlockBase c = controller();
        TakeoverTask task = c == null || !TakeoverExecution.checking(c) ? null : ready(c);
        if (task == null) return Collections.emptyIterator();
        return Collections.singletonList(new TakeoverExecution(this, c, task))
            .iterator();
    }

    protected void tickTasks(MTEMultiBlockBase c) {
        inspectModeIfIdle(c);
        if (c != null && c.mMaxProgresstime <= 0
            && hasReady()
            && SuperPatternModeBuffer.batch(c)
                .canInspectModes()) {
            MachineModeProbe.Result result = MachineModeProbe
                .select(c, TakeoverRecipes.ASSEMBLER.map().unlocalizedName);
            if (result == MachineModeProbe.Result.UNIQUE_MATCH) modeReadyAt = getBaseMetaTileEntity().getWorld()
                .getTotalWorldTime() + 1;
        }
        tickOrders();
    }
}
