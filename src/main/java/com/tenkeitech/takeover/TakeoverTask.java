/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Future;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import appeng.api.AEApi;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.storage.data.IAEStack;

/** All lists here contain real owned materials. Execution uses disposable copies of these lists. */
public class TakeoverTask {

    public enum State {
        PLANNING,
        WAITING,
        READY,
        DONE,
        FAILED,
        QUARANTINED
    }

    public enum Route {
        UNDECIDED,
        HUB
    }

    public final String id;
    public final NBTTagCompound recipe;
    public final TakeoverPlanTrace trace;
    public State state = State.PLANNING;
    public Route route = Route.UNDECIDED;
    public final List<IAEStack<?>> inputs = new ArrayList<>();
    public ICraftingLink link;
    public Future<ICraftingJob> future;
    public appeng.api.networking.IGrid calculationGrid;
    public long calculationStarted;
    public String error = "";
    public long delivered;
    public transient net.minecraft.entity.player.EntityPlayer previewPlayer;

    public TakeoverTask(NBTTagCompound recipe) {
        this(
            UUID.randomUUID()
                .toString(),
            recipe);
    }

    protected TakeoverTask(String id, NBTTagCompound recipe) {
        this.id = id;
        this.recipe = (NBTTagCompound) recipe.copy();
        this.trace = new TakeoverPlanTrace(id);
    }

    public TakeoverPattern pattern() {
        return new TakeoverPattern(id, recipe);
    }

    public NBTTagCompound save() {
        NBTTagCompound n = new NBTTagCompound();
        n.setString("id", id);
        n.setTag("recipe", recipe.copy());
        n.setString("state", state.name());
        n.setString("route", route.name());
        n.setString("error", error);
        n.setLong("delivered", delivered);
        n.setTag("inputs", saveStacks(inputs));
        if (link != null) {
            NBTTagCompound l = new NBTTagCompound();
            link.writeToNBT(l);
            n.setTag("link", l);
        }
        return n;
    }

    public static TakeoverTask load(NBTTagCompound n, ICraftingRequester requester) {
        String id = n.getString("id");
        UUID.fromString(id);
        TakeoverTask task = new TakeoverTask(id, n.getCompoundTag("recipe"));
        task.state = State.valueOf(n.getString("state"));
        task.route = Route.valueOf(n.getString("route"));
        task.error = n.getString("error");
        task.delivered = n.getLong("delivered");
        if (task.delivered < 0 || task.delivered > Integer.MAX_VALUE
            || (task.state == State.READY && task.route != Route.HUB)
            || (task.state == State.WAITING && task.route == Route.UNDECIDED))
            throw new IllegalArgumentException("Invalid takeover route or delivery count");
        loadStacks(n.getTagList("inputs", 10), task.inputs);
        if (n.hasKey("link")) task.link = AEApi.instance()
            .storage()
            .loadCraftingLink(n.getCompoundTag("link"), requester);
        if ((task.state == State.WAITING || task.state == State.READY) && task.link == null)
            throw new IllegalArgumentException("Missing AE job link");
        if (task.state == State.PLANNING && task.link != null)
            throw new IllegalArgumentException("Planning task already has an AE job link");
        if (task.state == State.PLANNING && !task.inputs.isEmpty())
            throw new IllegalArgumentException("Unsubmitted preview owns materials");
        // Reservations and calculations are rebuilt on the current grid after reload.
        if (task.state == State.PLANNING) task.route = Route.UNDECIDED;
        return task;
    }

    public static NBTTagList saveStacks(List<IAEStack<?>> stacks) {
        NBTTagList list = new NBTTagList();
        for (IAEStack<?> s : stacks) list.appendTag(s.toNBTGeneric());
        return list;
    }

    public static void loadStacks(NBTTagList list, List<IAEStack<?>> stacks) {
        loadStacks(list, stacks, 32);
    }

    public static void loadStacks(NBTTagList list, List<IAEStack<?>> stacks, int maxEntries) {
        if (list.tagCount() > maxEntries) throw new IllegalArgumentException("Oversized material ledger");
        for (int i = 0; i < list.tagCount(); i++) {
            IAEStack<?> s = IAEStack.fromNBTGeneric(list.getCompoundTagAt(i));
            if (s == null || s.getStackSize() <= 0
                || s.getStackSize() > Integer.MAX_VALUE
                || !(s instanceof appeng.api.storage.data.IAEItemStack
                    || s instanceof appeng.api.storage.data.IAEFluidStack))
                throw new IllegalArgumentException("Invalid real material");
            stacks.add(s);
        }
    }
}
