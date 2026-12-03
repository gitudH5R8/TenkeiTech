/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.machine;

import java.util.Collections;
import java.util.Iterator;

import com.tenkeitech.patternmode.MachineModeProbe;
import com.tenkeitech.patternmode.SuperPatternModeBuffer;
import com.tenkeitech.takeover.ExecutionStep;
import com.tenkeitech.takeover.TakeoverExecution;
import com.tenkeitech.takeover.TakeoverNetwork;
import com.tenkeitech.takeover.TakeoverOrder;
import com.tenkeitech.takeover.TakeoverPlanner;
import com.tenkeitech.takeover.TakeoverRecipes;
import com.tenkeitech.takeover.TakeoverStructure;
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

/** Exclusive assembler structure and permanent mode lock, using the shared recursive order model. */
@IMetaTileEntity.SkipGenerateDescription
public final class MTEGTFullTakeoverHub extends AbstractGTTakeoverHub {

    private String structureError = "";
    private MTEMultiBlockBase inspectedController;

    public MTEGTFullTakeoverHub(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    public MTEGTFullTakeoverHub(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, description, textures);
    }

    public MetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MTEGTFullTakeoverHub(mName, mTier, mDescriptionArray, mTextures);
    }

    public boolean isFullTakeover() {
        return true;
    }

    public String[] getDescription() {
        return GTSplit.splitLocalizedFormatted(
            "tenkeitech.machine.gt_full_takeover.desc",
            gregtech.api.enums.GTValues.TIER_COLORS[mTier] + gregtech.api.enums.GTValues.VN[mTier]);
    }

    public void structureChecked(MTEMultiBlockBase controller, String error) {
        inspectedController = controller;
        structureError = error;
    }

    public String healthError() {
        if (isActive()) try {
            if (TakeoverNetwork.onlineFullCount(getProxy().getGrid()) > 1) return "full_network_conflict";
        } catch (GridAccessException e) {
            return "offline";
        }
        if (!structureError.isEmpty() && inspectedController != null
            && SuperPatternModeBuffer.isLoaded(inspectedController)
            && TakeoverStructure.fullHubs(inspectedController)
                .contains(this))
            return structureError;
        String common = super.healthError();
        if (!common.isEmpty()) return common;
        MTEMultiBlockBase machine = controller();
        if (!machine.isAllowedToWork()) return machine.getBaseMetaTileEntity()
            .wasShutdown() ? "machine_shutdown" : "machine_disabled";
        // GT retains the old reason after a successful re-enable. Allowed-to-work is the live authority.
        return "";
    }

    protected boolean resolveRoute(TakeoverTask task, IGrid grid) throws GridAccessException {
        if (TakeoverNetwork.onlineFullCount(grid) != 1) return false;
        return resolveOrderRoute(task, grid);
    }

    public TakeoverTask ready(MTEMultiBlockBase machine) {
        if (machine == null || machine != controller()
            || !machine.mMachine
            || !machine.isAllowedToWork()
            || machine.mMaxProgresstime > 0
            || !isActive()
            || !healthError().isEmpty()
            || !MachineModeProbe.matches(machine, TakeoverRecipes.ASSEMBLER.map().unlocalizedName)) return null;
        TakeoverExecution.Scope scope = TakeoverExecution.scope();
        if (scope == null || scope.controller != machine || scope.succeeded != null) return null;
        for (TakeoverTask task : tasks) if (task.state == State.QUARANTINED) return null;
        for (TakeoverOrder order : tasks) if (isLiveOrder(order)) for (ExecutionStep step : order.steps)
            if (step.state == State.READY && step.remainingCrafts > 0 && TakeoverRecipes.find(step.recipe) != null) {
                try {
                    TakeoverPlanner check = new TakeoverPlanner(
                        getProxy(),
                        machineSource(),
                        null,
                        recipePreferences,
                        machine,
                        order);
                    GTRecipe recipe = TakeoverRecipes.find(step.recipe);
                    check.checkVoltage(recipe);
                    if (!hasReservedCatalysts(order, recipe)) {
                        fail(order, "missing_catalyst");
                        return null;
                    }
                    return step;
                } catch (TakeoverPlanner.Failure failure) {
                    if (order.previewPlayer != null) failure.notifyPlayer(order.previewPlayer);
                    fail(order, failure.key);
                    return null;
                }
            }
        return null;
    }

    public void quarantineUntrackedProcessing(MTEMultiBlockBase machine) {
        for (TakeoverTask task : tasks) if (isLiveOrder(task)) {
            quarantine(task, "processing", new IllegalStateException("Untracked full-takeover execution"));
        }
    }

    protected void tickTasks(MTEMultiBlockBase machine) {
        if (machine != null && machine.mMachine && TakeoverStructure.idle(machine))
            MachineModeProbe.select(machine, TakeoverRecipes.ASSEMBLER.map().unlocalizedName);
        tickOrders();
    }

    public Iterator<? extends IDualInputInventory> inventories() {
        MTEMultiBlockBase machine = controller();
        TakeoverTask step = machine == null ? null : ready(machine);
        return step == null ? Collections.emptyIterator()
            : Collections.singletonList(new TakeoverExecution(this, machine, step))
                .iterator();
    }

}
