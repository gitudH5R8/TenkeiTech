/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.tenkeitech.machine.MTEGTFullTakeoverHub;
import com.tenkeitech.patternmode.MachineModeProbe;

import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;

/** Structural ownership is independent of enable state, AE links and pending refund ledgers. */
public final class TakeoverStructure {

    private TakeoverStructure() {}

    public static List<MTEGTFullTakeoverHub> fullHubs(MTEMultiBlockBase controller) {
        Set<MTEGTFullTakeoverHub> hubs = new LinkedHashSet<>();
        for (Object hatch : controller.mDualInputHatches) if (hatch instanceof MTEGTFullTakeoverHub hub) hubs.add(hub);
        for (Object bus : controller.mInputBusses) if (bus instanceof MTEGTFullTakeoverHub hub) hubs.add(hub);
        return new ArrayList<>(hubs);
    }

    public static String inspect(MTEMultiBlockBase controller) {
        List<MTEGTFullTakeoverHub> hubs = fullHubs(controller);
        if (hubs.isEmpty()) return "";
        String error = "";
        if (hubs.size() != 1) error = "multiple_full_structure";
        else if (!controller.mInputHatches.isEmpty()) error = "other_fluid_inputs";
        else if (controller.mDualInputHatches.stream()
            .anyMatch(hatch -> hatch != hubs.get(0))) error = "other_dual_inputs";
        else if (controller.mInputBusses.stream()
            .anyMatch(bus -> bus != hubs.get(0))) error = "other_item_inputs";
        else if (!((TakeoverController) controller).tenkeitech$hasProcessingLogic()) error = "unsupported_machine";
        else {
            MachineModeProbe.Result mode = MachineModeProbe
                .inspectUnique(controller, TakeoverRecipes.ASSEMBLER.map().unlocalizedName);
            if (mode != MachineModeProbe.Result.ALREADY_MATCHED && mode != MachineModeProbe.Result.UNIQUE_MATCH)
                error = mode == MachineModeProbe.Result.AMBIGUOUS ? "ambiguous_assembler" : "assembler_mode";
        }
        for (MTEGTFullTakeoverHub hub : hubs) hub.structureChecked(controller, error);
        return error;
    }

    public static boolean lockMode(MTEMultiBlockBase controller) {
        return !fullHubs(controller).isEmpty()
            && MachineModeProbe.matches(controller, TakeoverRecipes.ASSEMBLER.map().unlocalizedName);
    }

    public static boolean idle(MTEMultiBlockBase controller) {
        if (controller.mMaxProgresstime > 0) return false;
        if (controller.mOutputItems != null) for (net.minecraft.item.ItemStack item : controller.mOutputItems)
            if (item != null && item.stackSize > 0) return false;
        if (controller.mOutputFluids != null)
            for (net.minecraftforge.fluids.FluidStack fluid : controller.mOutputFluids)
                if (fluid != null && fluid.amount > 0) return false;
        return true;
    }
}
