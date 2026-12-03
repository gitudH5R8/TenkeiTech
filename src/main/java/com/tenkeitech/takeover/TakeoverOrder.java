/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.storage.data.IAEStack;

/** One top-level request/link, its complete temporary DAG and independently queued real deliveries. */
public final class TakeoverOrder extends TakeoverTask {

    public final Map<String, NBTTagCompound> patterns = new LinkedHashMap<>();
    public final Map<String, Long> limits = new LinkedHashMap<>();
    public final Map<String, Long> accepted = new LinkedHashMap<>();
    public final List<ExecutionStep> steps = new ArrayList<>();
    public final List<IAEStack<?>> borrowed = new ArrayList<>();
    public boolean expanded;
    public transient appeng.api.networking.IGrid plannedGrid;

    public TakeoverOrder(NBTTagCompound recipe) {
        super(recipe);
    }

    private TakeoverOrder(String id, NBTTagCompound recipe) {
        super(id, recipe);
    }

    public TakeoverPattern pattern(String step) {
        NBTTagCompound key = patterns.get(step);
        return key == null ? null : new TakeoverPattern(id, step, key);
    }

    public NBTTagCompound save() {
        NBTTagCompound n = super.save();
        n.setTag("borrowed", saveStacks(borrowed));
        NBTTagList definitions = new NBTTagList();
        for (Map.Entry<String, NBTTagCompound> entry : patterns.entrySet()) {
            NBTTagCompound p = new NBTTagCompound();
            p.setString("id", entry.getKey());
            p.setTag(
                "recipe",
                entry.getValue()
                    .copy());
            p.setLong("limit", limits.get(entry.getKey()));
            p.setLong("accepted", accepted.getOrDefault(entry.getKey(), 0L));
            definitions.appendTag(p);
        }
        n.setTag("patterns", definitions);
        NBTTagList execution = new NBTTagList();
        for (ExecutionStep step : steps) execution.appendTag(step.save());
        n.setTag("steps", execution);
        return n;
    }

    public static TakeoverOrder loadOrder(NBTTagCompound n, ICraftingRequester requester) {
        TakeoverTask envelope = TakeoverTask.load(n, requester);
        TakeoverOrder order = new TakeoverOrder(envelope.id, envelope.recipe);
        order.state = envelope.state;
        order.route = envelope.route;
        order.error = envelope.error;
        order.delivered = envelope.delivered;
        order.link = envelope.link;
        if (order.state == State.READY) throw new IllegalArgumentException("Invalid order envelope state");
        if (!envelope.inputs.isEmpty()) throw new IllegalArgumentException("Order envelope owns step inputs");
        loadStacks(n.getTagList("borrowed", 10), order.borrowed, TakeoverCatalysts.MAX_TYPES);
        if (order.state == State.PLANNING && !order.borrowed.isEmpty())
            throw new IllegalArgumentException("Unsubmitted preview owns catalysts");
        NBTTagList definitions = n.getTagList("patterns", 10);
        NBTTagList steps = n.getTagList("steps", 10);
        if (definitions.tagCount() == 0 || definitions.tagCount() > 64 || steps.tagCount() > 256)
            throw new IllegalArgumentException("Oversized or empty order");
        for (int i = 0; i < definitions.tagCount(); i++) {
            NBTTagCompound p = definitions.getCompoundTagAt(i);
            String id = p.getString("id");
            UUID.fromString(id);
            long limit = p.getLong("limit"), accepted = p.getLong("accepted");
            if (order.patterns.put(id, p.getCompoundTag("recipe")) != null || limit < 1
                || accepted < 0
                || id.equals(order.id) && accepted > 1) throw new IllegalArgumentException("Invalid step pattern");
            order.limits.put(id, limit);
            order.accepted.put(id, accepted);
        }
        if (!order.recipe.equals(order.patterns.get(order.id)) || order.limits.get(order.id) != 1)
            throw new IllegalArgumentException("Invalid top-level pattern");
        java.util.Set<String> ids = new java.util.HashSet<>();
        Map<String, Long> outstanding = new LinkedHashMap<>();
        for (int i = 0; i < steps.tagCount(); i++) {
            ExecutionStep step = ExecutionStep.load(steps.getCompoundTagAt(i));
            if (!ids.add(step.id) || !step.recipe.equals(order.patterns.get(step.patternId)))
                throw new IllegalArgumentException("Invalid step identity");
            long count = Math.addExact(outstanding.getOrDefault(step.patternId, 0L), (long) step.remainingCrafts);
            if (count > order.accepted.getOrDefault(step.patternId, 0L))
                throw new IllegalArgumentException("Unaccepted execution count");
            outstanding.put(step.patternId, count);
            step.link = order.link;
            order.steps.add(step);
        }
        order.expanded = true;
        return order;
    }
}
