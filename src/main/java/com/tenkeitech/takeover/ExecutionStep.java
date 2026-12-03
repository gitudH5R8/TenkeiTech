/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;

/** One real CPU delivery, consumed in native-machine-sized rounds. Never owns a second AE link. */
public final class ExecutionStep extends TakeoverTask {

    public final String patternId;
    public int remainingCrafts;

    public ExecutionStep(String patternId, NBTTagCompound recipe, int crafts) {
        this(
            UUID.randomUUID()
                .toString(),
            patternId,
            recipe,
            crafts);
    }

    private ExecutionStep(String id, String patternId, NBTTagCompound recipe, int crafts) {
        super(id, recipe);
        this.patternId = patternId;
        remainingCrafts = crafts;
        state = State.READY;
        route = Route.HUB;
    }

    public NBTTagCompound save() {
        NBTTagCompound n = new NBTTagCompound();
        n.setString("id", id);
        n.setString("pattern", patternId);
        n.setTag("recipe", recipe.copy());
        n.setString("state", state.name());
        n.setInteger("remaining", remainingCrafts);
        n.setTag("inputs", saveStacks(inputs));
        return n;
    }

    public static ExecutionStep load(NBTTagCompound n) {
        UUID.fromString(n.getString("id"));
        UUID.fromString(n.getString("pattern"));
        ExecutionStep step = new ExecutionStep(
            n.getString("id"),
            n.getString("pattern"),
            n.getCompoundTag("recipe"),
            n.getInteger("remaining"));
        step.state = State.valueOf(n.getString("state"));
        // Zero-craft steps can still own unconsumed inputs awaiting storage space.
        if (step.remainingCrafts < 0 || step.state != State.READY)
            throw new IllegalArgumentException("Invalid execution step");
        loadStacks(n.getTagList("inputs", 10), step.inputs);
        return step;
    }
}
