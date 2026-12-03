/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.ArrayList;
import java.util.List;

import appeng.api.storage.data.IAEStack;
import appeng.util.inv.MEInventoryCrafting;

/** Exact positive integral multiplier validation before any inventory changes hands. */
public final class TakeoverInputs {

    private TakeoverInputs() {}

    public static int multiplier(TakeoverPattern pattern, MEInventoryCrafting table, List<IAEStack<?>> received) {
        for (int i = 0; i < table.getSizeInventory(); i++) {
            IAEStack<?> stack = table.getAEStackInSlot(i);
            if (stack == null) continue;
            if (stack.getStackSize() < 1 || stack.getStackSize() > Integer.MAX_VALUE) return 0;
            IAEStack<?> matching = null;
            for (IAEStack<?> entry : received) if (entry.isSameType(stack)) {
                matching = entry;
                break;
            }
            if (matching == null) received.add(stack.copy());
            else {
                long total = matching.getStackSize() + stack.getStackSize();
                if (total > Integer.MAX_VALUE) return 0;
                matching.setStackSize(total);
            }
        }
        List<IAEStack<?>> left = new ArrayList<>(received);
        long multiplier = -1;
        for (IAEStack<?> required : pattern.getCondensedAEInputs()) {
            IAEStack<?> matching = null;
            for (IAEStack<?> got : left) if (got.isSameType(required)) {
                matching = got;
                break;
            }
            if (matching == null || required.getStackSize() < 1
                || matching.getStackSize() % required.getStackSize() != 0) return 0;
            long count = matching.getStackSize() / required.getStackSize();
            if (count < 1 || count > Integer.MAX_VALUE || multiplier != -1 && multiplier != count) return 0;
            multiplier = count;
            left.remove(matching);
        }
        if (!left.isEmpty()) return 0;
        if (multiplier == -1) multiplier = 1;
        for (IAEStack<?> output : pattern.getCondensedAEOutputs())
            if (output.getStackSize() < 1 || multiplier > Integer.MAX_VALUE / output.getStackSize()) return 0;
        return (int) multiplier;
    }
}
