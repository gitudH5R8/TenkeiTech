/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.machine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.google.common.collect.ImmutableSet;
import com.tenkeitech.TenkeiTech;
import com.tenkeitech.gui.MTEGTTakeoverHubGui;
import com.tenkeitech.patternmode.SuperPatternModeBuffer;
import com.tenkeitech.takeover.ExecutionStep;
import com.tenkeitech.takeover.TakeoverCatalysts;
import com.tenkeitech.takeover.TakeoverController;
import com.tenkeitech.takeover.TakeoverExecution;
import com.tenkeitech.takeover.TakeoverInputs;
import com.tenkeitech.takeover.TakeoverNetwork;
import com.tenkeitech.takeover.TakeoverOrder;
import com.tenkeitech.takeover.TakeoverPattern;
import com.tenkeitech.takeover.TakeoverPlanTrace.Span;
import com.tenkeitech.takeover.TakeoverPlanner;
import com.tenkeitech.takeover.TakeoverRecipes;
import com.tenkeitech.takeover.TakeoverTask;
import com.tenkeitech.takeover.TakeoverTask.Route;
import com.tenkeitech.takeover.TakeoverTask.State;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.config.SecurityPermissions;
import appeng.api.implementations.IPowerChannelState;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingProviderHelper;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.events.MENetworkCraftingPatternChange;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.util.AECableType;
import appeng.api.util.DimensionalCoord;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.me.helpers.IGridProxyable;
import appeng.util.Platform;
import appeng.util.inv.MEInventoryCrafting;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.interfaces.tileentity.IVoidable;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.VoidProtectionHelper;
import gregtech.common.tileentities.machines.IDualInputHatch;
import gregtech.common.tileentities.machines.IDualInputInventory;
import gregtech.common.tileentities.machines.IHatchWatcher;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;

@IMetaTileEntity.SkipGenerateDescription
public abstract class AbstractGTTakeoverHub extends MTEHatchInputBus
    implements IDualInputHatch, IGridProxyable, IPowerChannelState, ICraftingProvider, ICraftingRequester {

    protected final List<TakeoverOrder> tasks = new ArrayList<>();
    protected final Map<String, String> recipePreferences = new HashMap<>();
    private AENetworkProxy proxy;
    private boolean deliveringToStorage;
    protected boolean patternsChanged = true;
    protected NBTTagCompound preserved;

    public AbstractGTTakeoverHub(int id, String name, String regionalName) {
        super(id, name, regionalName, 4, 0, null);
        disableSort = true;
    }

    public AbstractGTTakeoverHub(String name, int tier, String[] description, ITexture[][][] textures) {
        super(name, tier, 0, description, textures);
        disableSort = true;
    }

    public abstract boolean isFullTakeover();

    public abstract TakeoverTask ready(MTEMultiBlockBase controller);

    protected abstract boolean resolveRoute(TakeoverTask task, IGrid grid) throws GridAccessException;

    protected abstract void tickTasks(MTEMultiBlockBase controller);

    public abstract String[] getDescription();

    public ITexture[] getTexturesActive(ITexture base) {
        return new ITexture[] { base,
            TextureFactory.of(gregtech.api.enums.Textures.BlockIcons.OVERLAY_ME_INPUT_HATCH_ACTIVE) };
    }

    public ITexture[] getTexturesInactive(ITexture base) {
        return new ITexture[] { base,
            TextureFactory.of(gregtech.api.enums.Textures.BlockIcons.OVERLAY_ME_INPUT_HATCH) };
    }

    public ITexture getCasingTexture() {
        ITexture texture = super.getCasingTexture();
        return texture == null ? WirelessMachineTextures.evCasing(ForgeDirection.NORTH) : texture;
    }

    public boolean allowSelectCircuit() {
        return false;
    }

    public boolean isFacingValid(ForgeDirection facing) {
        return facing != null && facing != ForgeDirection.UNKNOWN;
    }

    public AENetworkProxy getProxy() {
        if (proxy == null) {
            proxy = new AENetworkProxy(this, "proxy", getStackForm(1), true);
            proxy.setFlags(GridFlags.REQUIRE_CHANNEL);
            proxy.setValidSides(EnumSet.of(getBaseMetaTileEntity().getFrontFacing()));
        }
        return proxy;
    }

    public void gridChanged() {
        patternsChanged = true;
        for (TakeoverTask task : tasks) if (task.state == State.PLANNING) {
            resetPlan(task);
            task.calculationGrid = null;
            task.route = Route.UNDECIDED;
        }
        markDirty();
        notifyNetworkControllers();
    }

    public IGridNode getGridNode(ForgeDirection side) {
        return getProxy().getNode();
    }

    public IGridNode getActionableNode() {
        return getProxy().getNode();
    }

    protected MachineSource machineSource() {
        // The physical GT tile exposes the same node and is recognizable by AE crafting diagnostics.
        return new MachineSource((IActionHost) getBaseMetaTileEntity());
    }

    public DimensionalCoord getLocation() {
        return new DimensionalCoord(
            getBaseMetaTileEntity().getWorld(),
            getBaseMetaTileEntity().getXCoord(),
            getBaseMetaTileEntity().getYCoord(),
            getBaseMetaTileEntity().getZCoord());
    }

    public AECableType getCableConnectionType(ForgeDirection side) {
        return side == getBaseMetaTileEntity().getFrontFacing() ? AECableType.SMART : AECableType.NONE;
    }

    public void onFacingChange() {
        if (proxy != null) proxy.setValidSides(EnumSet.of(getBaseMetaTileEntity().getFrontFacing()));
    }

    public boolean isPowered() {
        return getProxy().isPowered();
    }

    public boolean isActive() {
        return preserved == null && getProxy().isActive();
    }

    public void onFirstTick(IGregTechTileEntity tile) {
        super.onFirstTick(tile);
        if (tile.isServerSide()) getProxy().onReady();
    }

    public void onUnload() {
        discardCalculations();
        tasks.removeIf(task -> task.state == State.PLANNING);
        notifyNetworkControllers();
        if (proxy != null) proxy.onChunkUnload();
        super.onUnload();
    }

    public void onRemoval() {
        discardCalculations();
        notifyNetworkControllers();
        if (proxy != null) proxy.invalidate();
        super.onRemoval();
    }

    private void discardCalculations() {
        for (TakeoverTask task : tasks) {
            if (task.state == State.PLANNING) task.trace.finish("hub-unloaded-or-removed");
            if (task.future != null) task.future.cancel(true);
            task.future = null;
        }
    }

    public List<TakeoverOrder> orders() {
        return Collections.unmodifiableList(tasks);
    }

    public List<TakeoverPattern> reservationPatterns(TakeoverOrder order) {
        if (order.route != Route.HUB || order.state != State.PLANNING && !isLiveOrder(order))
            return Collections.emptyList();
        List<TakeoverPattern> result = new ArrayList<>();
        for (String id : order.patterns.keySet()) result.add(order.pattern(id));
        return result;
    }

    /** Remote orders must originate from an authorized terminal on this exact active grid. */
    public boolean canOrderFromNetwork(EntityPlayer player, IGrid grid) {
        if (player == null || grid == null || !SuperPatternModeBuffer.isLoaded(this) || !isActive()) return false;
        try {
            return getProxy().getGrid() == grid && getProxy().getSecurity()
                .hasPermission(player, SecurityPermissions.BUILD)
                && getProxy().getSecurity()
                    .hasPermission(player, SecurityPermissions.CRAFT)
                && canEnqueue();
        } catch (GridAccessException e) {
            return false;
        }
    }

    public TakeoverTask previewFromNetwork(String hash, EntityPlayer player, IGrid grid) {
        if (rejectUnhealthy(player)) return null;
        if (tasks.size() >= 32) {
            TakeoverNetwork.notice(player, "queue_full");
            return null;
        }
        if (!canOrderFromNetwork(player, grid)) {
            TakeoverNetwork.notice(player, "rejected");
            return null;
        }
        return preview(hash, player);
    }

    /** Shared by the initial order and the explicit Start action; never used by machine ticks. */
    public boolean rejectUnhealthy(EntityPlayer player) {
        String error = healthError();
        if (error.isEmpty()) return false;
        String detail = error.equals("machine_shutdown") ? shutdownDetail(controller()) : "";
        if (error.equals("machine_shutdown") && !detail.isEmpty()) {
            TakeoverNetwork.notice(player, "shutdown_reason", detail);
        } else TakeoverNetwork.notice(player, error);
        return true;
    }

    protected static String shutdownDetail(MTEMultiBlockBase machine) {
        if (machine == null || machine.getBaseMetaTileEntity() == null) return "";
        gregtech.api.util.shutdown.ShutDownReason reason = machine.getBaseMetaTileEntity()
            .getLastShutDownReason();
        if (reason == null) return "";
        String detail = reason.getDisplayString();
        return detail == null ? "" : detail.trim();
    }

    protected boolean reject(TakeoverTask task, String reason) {
        TakeoverNetwork.notice(task.previewPlayer, reason);
        return false;
    }

    public boolean canViewPlan(EntityPlayer player, IGrid grid, TakeoverTask task) {
        if (task(task.id) != task || task.state != State.PLANNING
            || !isActive()
            || !SuperPatternModeBuffer.isLoaded(this)) return false;
        // Keep an authorized plan open while machine health changes; Start reports the live specific cause.
        try {
            return getProxy().getGrid() == grid && getProxy().getSecurity()
                .hasPermission(player, SecurityPermissions.BUILD)
                && getProxy().getSecurity()
                    .hasPermission(player, SecurityPermissions.CRAFT);
        } catch (GridAccessException e) {
            return false;
        }
    }

    protected boolean canEnqueue() {
        return tasks.size() < 32 && healthError().isEmpty();
    }

    public String healthError() {
        if (preserved != null) return "quarantined";
        if (!isActive()) return "offline";
        MTEMultiBlockBase c = controller();
        if (c == null) return "unformed";
        if (!((TakeoverController) c).tenkeitech$hasProcessingLogic()) return "unsupported_machine";
        if (!c.isAllowedToWork()) return c.getBaseMetaTileEntity()
            .wasShutdown() ? "machine_shutdown" : "machine_disabled";
        return "";
    }

    protected TakeoverTask preview(String hash, EntityPlayer player) {
        if (!canEnqueue()) {
            if (!rejectUnhealthy(player)) TakeoverNetwork.notice(player, "queue_full");
            return null;
        }
        GTRecipe recipe = TakeoverRecipes.find(hash);
        NBTTagCompound key = recipe == null ? null : TakeoverRecipes.key(recipe);
        if (key == null || TakeoverRecipes.find(key) != recipe) {
            TakeoverNetwork.notice(player, "recipe_changed");
            return null;
        }
        TakeoverOrder task = createTask(key, player);
        if (task == null) return null;
        task.previewPlayer = player;
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        task.trace.open(
            hash,
            tile.getWorld().provider.dimensionId + ":"
                + tile.getXCoord()
                + ","
                + tile.getYCoord()
                + ","
                + tile.getZCoord(),
            tile.getWorld()
                .getTotalWorldTime());
        tasks.add(task);
        // An undecided preview exposes no pattern. Resolve its route before requesting a cache rebuild.
        markDirty();
        return task;
    }

    protected TakeoverOrder createTask(NBTTagCompound key, EntityPlayer player) {
        TakeoverOrder order = new TakeoverOrder(key);
        order.previewPlayer = player;
        try {
            TakeoverPlanner planner = new TakeoverPlanner(
                getProxy(),
                machineSource(),
                player,
                recipePreferences,
                controller(),
                order);
            planner.expand();
            checkOutputSpace(order, controller());
            planner.sendAutoRecipeMessages();
            int missing = controller().getIdealStatus() - controller().getRepairStatus();
            if (missing > 0 && player != null)
                player.addChatMessage(new ChatComponentTranslation("tenkeitech.gui.gt_takeover.maintenance", missing));
            return order;
        } catch (TakeoverPlanner.Failure failure) {
            failure.rejectPlayer(player);
        } catch (ArithmeticException overflow) {
            new TakeoverPlanner.Failure("demand_overflow").rejectPlayer(player);
        } catch (GridAccessException e) {
            new TakeoverPlanner.Failure("offline").rejectPlayer(player);
        }
        return null;
    }

    protected TakeoverOrder loadTask(NBTTagCompound data) {
        TakeoverOrder order = TakeoverOrder.loadOrder(data, this);
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (TakeoverOrder previous : tasks) for (ExecutionStep step : previous.steps) {
            ids.add(step.id);
        }
        for (ExecutionStep step : order.steps) {
            if (!ids.add(step.id)) throw new IllegalArgumentException("Duplicate saved execution");
        }
        return order;
    }

    protected void checkOutputSpace(TakeoverOrder order, IVoidable machine) {
        if (machine.getOutputBusses()
            .stream()
            .noneMatch(java.util.Objects::nonNull)) throw new TakeoverPlanner.Failure("no_output_bus");
        for (NBTTagCompound key : order.patterns.values()) {
            GTRecipe recipe = TakeoverRecipes.find(key);
            if (recipe == null) throw new TakeoverPlanner.Failure("recipe_changed");
            ItemStack output = recipe.mOutputs[0].copy();
            VoidProtectionHelper helper = new VoidProtectionHelper().setMachine(machine, true, false)
                .setItemOutputs(new ItemStack[] { output })
                .setMaxParallel(1)
                .build();
            if (helper.isItemFull() || helper.getMaxParallel() < 1)
                throw new TakeoverPlanner.Failure("output_bus_full", output.getDisplayName());
        }
    }

    protected boolean resolveOrderRoute(TakeoverTask task, IGrid grid) throws GridAccessException {
        TakeoverOrder order = (TakeoverOrder) task;
        if (!order.expanded || order.plannedGrid != grid) {
            order.expanded = false;
            order.patterns.clear();
            order.limits.clear();
            order.accepted.clear();
            try {
                TakeoverPlanner planner = new TakeoverPlanner(
                    getProxy(),
                    machineSource(),
                    order.previewPlayer,
                    recipePreferences,
                    controller(),
                    order);
                planner.expand();
                checkOutputSpace(order, controller());
                planner.sendAutoRecipeMessages();
            } catch (TakeoverPlanner.Failure failure) {
                failure.notifyPlayer(order.previewPlayer);
                fail(order, failure.key);
                return false;
            } catch (ArithmeticException overflow) {
                fail(order, "demand_overflow");
                return false;
            }
        }
        for (NBTTagCompound key : order.patterns.values()) if (TakeoverRecipes.find(key) == null) {
            fail(order, "recipe_changed");
            return false;
        }
        if (order.route == Route.UNDECIDED) {
            if (TakeoverNetwork.reservationConflict(grid, this, order)) return false;
            order.route = Route.HUB;
            patternsChanged = true;
            markDirty();
            return false;
        }
        // One event publishes the entire DAG. Wait until every pattern is visible in AE's cache.
        for (String id : order.patterns.keySet()) {
            TakeoverPattern wanted = order.pattern(id);
            boolean visible = false;
            for (ICraftingPatternDetails candidate : getProxy().getCrafting()
                .getCraftingFor(wanted.getCondensedAEOutputs()[0], null, 0, getBaseMetaTileEntity().getWorld())) {
                if (candidate instanceof TakeoverPattern temporary) {
                    if (wanted.equals(temporary)) visible = true;
                    else return false;
                }
            }
            if (!visible) return false;
        }
        return true;
    }

    public void provideCrafting(ICraftingProviderHelper helper) {
        if (!isActive()) return;
        if (!isFullTakeover()) try {
            if (TakeoverNetwork.onlineFullCount(getProxy().getGrid()) > 0) return;
        } catch (GridAccessException e) {
            return;
        }
        for (TakeoverOrder order : tasks) {
            if (order.route != Route.HUB || order.state != State.PLANNING && !isLiveOrder(order)) continue;
            for (String id : order.patterns.keySet()) if (TakeoverRecipes.find(order.patterns.get(id)) != null)
                helper.addCraftingOption(this, order.pattern(id));
        }
    }

    public boolean pushPattern(ICraftingPatternDetails details, InventoryCrafting table) {
        if (!(details instanceof TakeoverPattern pattern) || !(table instanceof MEInventoryCrafting inventory)
            || !isActive()
            || !healthError().isEmpty()) return false;
        TakeoverOrder order = task(pattern.task);
        if (order == null || order.route != Route.HUB || !isLiveOrder(order) || order.steps.size() >= 256) return false;
        TakeoverPattern expected = order.pattern(pattern.step);
        if (expected == null || !ItemStack.areItemStacksEqual(expected.getPattern(), pattern.getPattern()))
            return false;
        List<IAEStack<?>> real = new ArrayList<>();
        int count = TakeoverInputs.multiplier(expected, inventory, real);
        long accepted = order.accepted.getOrDefault(pattern.step, 0L);
        if (count < 1 || accepted > Long.MAX_VALUE - count
            || pattern.step.equals(order.id) && (count != 1 || accepted != 0)) return false;
        ExecutionStep step = new ExecutionStep(pattern.step, order.patterns.get(pattern.step), count);
        step.inputs.addAll(real);
        step.link = order.link;
        order.steps.add(step);
        order.accepted.put(pattern.step, accepted + count);
        markDirty();
        notifyWatchers();
        return true;
    }

    public TakeoverOrder owner(String id) {
        for (TakeoverOrder order : tasks) for (ExecutionStep step : order.steps) if (step.id.equals(id)) return order;
        return null;
    }

    protected boolean hasReservedCatalysts(TakeoverOrder order, GTRecipe recipe) {
        if (order == null || recipe == null) return false;
        for (IAEStack<?> wanted : TakeoverCatalysts.forRecipe(recipe))
            if (TakeoverCatalysts.find(order.borrowed, wanted) == null) return false;
        return true;
    }

    /** Returns backing entries only for this step's declared catalysts, never the whole order ledger. */
    public List<IAEStack<?>> stepCatalysts(TakeoverTask task) {
        TakeoverOrder order = owner(task.id);
        GTRecipe recipe = TakeoverRecipes.find(task.recipe);
        if (order == null || recipe == null) return Collections.emptyList();
        List<IAEStack<?>> result = new ArrayList<>();
        for (IAEStack<?> wanted : TakeoverCatalysts.forRecipe(recipe)) {
            IAEStack<?> reserved = TakeoverCatalysts.find(order.borrowed, wanted);
            if (reserved != null) result.add(reserved);
        }
        return result;
    }

    public void closePreview(TakeoverTask task) {
        if (task(task.id) != task || task.state != State.PLANNING) return;
        task.trace.finish("preview-closed");
        resetPlan(task);
        tasks.remove(task);
        if (task.route == Route.HUB) patternsChanged = true;
        markDirty();
    }

    public boolean hasTask(String id) {
        return task(id) != null;
    }

    public boolean acceptsCpu(ICraftingPatternDetails details, ICraftingLink cpuLink) {
        if (!(details instanceof TakeoverPattern pattern) || cpuLink == null) return false;
        TakeoverTask task = task(pattern.task);
        return task != null && task.link != null
            && task.link.getCraftingID()
                .equals(cpuLink.getCraftingID());
    }

    protected TakeoverOrder task(String id) {
        for (TakeoverOrder task : tasks) if (task.id.equals(id)) return task;
        return null;
    }

    public MTEMultiBlockBase controller() {
        MTEMultiBlockBase found = null;
        for (IHatchWatcher watcher : watchers) if (watcher instanceof MTEMultiBlockBase c && c.mMachine
            && SuperPatternModeBuffer.isLoaded(c)
            && c.mDualInputHatches.contains(this)) {
                if (found != null && found != c) return null;
                found = c;
            }
        return found;
    }

    private void notifyNetworkControllers() {
        notifyWatchers();
        // A full hub joining or leaving also changes the other hubs' network-conflict checks.
        try {
            int visited = 0;
            for (IGridNode node : com.tenkeitech.takeover.TakeoverNetwork.hubNodes(getProxy().getGrid())) {
                if (++visited > 256) break;
                if (node.getMachine() instanceof AbstractGTTakeoverHub hub && hub != this) hub.notifyWatchers();
            }
        } catch (GridAccessException ignored) {}
    }

    protected static boolean isLiveOrder(TakeoverTask task) {
        return task.state != State.QUARANTINED && task.state != State.FAILED
            && task.state != State.DONE
            && task.link != null
            && !task.link.isCanceled()
            && !task.link.isDone();
    }

    public void started(TakeoverTask task, TakeoverExecution execution) {
        ExecutionStep step = (ExecutionStep) task;
        TakeoverOrder order = owner(step.id);
        if (order == null || execution.executedCrafts < 1 || execution.executedCrafts > step.remainingCrafts)
            throw new IllegalStateException("Invalid committed parallel count");
        execution.commit();
        step.remainingCrafts -= execution.executedCrafts;
        if (step.remainingCrafts == 0 && step.inputs.isEmpty()) order.steps.remove(step);
        else step.state = State.READY;
        if (!isFullTakeover()) order.error = "";
        execution.controller.markDirty();
        markDirty();
    }

    /** Mode selection stays in each physical hub; order/link and real-material cleanup share one path. */
    protected void tickOrders() {
        for (TakeoverOrder order : new ArrayList<>(tasks)) {
            if (order.state == State.PLANNING || order.state == State.QUARANTINED) continue;
            if (order.state != State.FAILED && (order.link == null || order.link.isCanceled()))
                fail(order, "cancelled");
            else if (order.state != State.FAILED && order.link != null
                && order.link.isDone()
                && order.state != State.DONE) {
                    order.state = State.DONE;
                    patternsChanged = true;
                    markDirty();
                }
            for (ExecutionStep step : new ArrayList<>(order.steps)) {
                if (step.remainingCrafts == 0) {
                    if (!drain(order, step.inputs)) break;
                    order.steps.remove(step);
                    markDirty();
                }
            }
            if (order.state == State.QUARANTINED) continue;
            if ((order.state == State.DONE || order.state == State.FAILED)
                && (isFullTakeover() || order.link == null || order.link.isDone() || order.link.isCanceled())
                && refund(order)
                && settled(order)) {
                tasks.remove(order);
                patternsChanged = true;
                markDirty();
                if (!isFullTakeover()) notifyWatchers();
            }
        }
    }

    public boolean isBusy() {
        return !isActive();
    }

    public ImmutableSet<ICraftingLink> getRequestedJobs() {
        ImmutableSet.Builder<ICraftingLink> out = ImmutableSet.builder();
        for (TakeoverTask task : tasks) if (task.link != null) out.add(task.link);
        return out.build();
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    public IAEStack<?> injectCraftedItems(ICraftingLink link, IAEStack<?> stack, Actionable action) {
        if (deliveringToStorage || stack == null || stack.getStackSize() <= 0) return stack;
        for (TakeoverTask task : tasks) if (task.link == link) {
            IAEItemStack wanted = requestedOutput(task);
            if (wanted == null || !wanted.isSameType(stack)) break;
            deliveringToStorage = true;
            try {
                if (!isActive()) return stack;
                IMEMonitor monitor = getProxy().getStorage()
                    .getMEMonitor(stack.getStackType());
                // Storage simulation can re-enter the native CPU's requester; the guard declines that nested call.
                IAEStack<?> remainder = action == Actionable.SIMULATE
                    ? monitor.injectItems(stack.copy(), Actionable.SIMULATE, machineSource())
                    : Platform.poweredInsert(getProxy().getEnergy(), monitor, stack.copy(), machineSource());
                if (remainder != null && (!stack.isSameType(remainder) || remainder.getStackSize() < 0
                    || remainder.getStackSize() > stack.getStackSize()))
                    throw new IllegalStateException("Invalid ME remainder");
                if (action == Actionable.MODULATE) {
                    long accepted = stack.getStackSize() - (remainder == null ? 0 : remainder.getStackSize());
                    if (accepted > 0) {
                        task.delivered += Math.min(accepted, Math.max(0, wanted.getStackSize() - task.delivered));
                        if (task.delivered == wanted.getStackSize()
                            && (task.state == State.WAITING || task.state == State.READY)) {
                            task.state = State.DONE;
                            patternsChanged = true;
                        }
                        markDirty();
                    }
                }
                return remainder;
            } catch (GridAccessException e) {
                return stack;
            } finally {
                deliveringToStorage = false;
            }
        }
        return stack;
    }

    protected static IAEItemStack requestedOutput(TakeoverTask task) {
        GTRecipe recipe = TakeoverRecipes.find(task.recipe);
        return recipe == null ? null
            : AEApi.instance()
                .storage()
                .createItemStack(recipe.mOutputs[0].copy());
    }

    public void jobStateChange(ICraftingLink link) {
        markDirty();
        notifyWatchers();
    }

    public void onPostTick(IGregTechTileEntity tile, long timer) {
        super.onPostTick(tile, timer);
        if (!tile.isServerSide() || preserved != null) return;
        boolean active = isActive();
        if (active != tile.isActive()) {
            tile.setActive(active);
            notifyNetworkControllers();
        }
        // Coalesce actual changes until the next tile tick instead of adding a ten-tick planning delay.
        if (patternsChanged && isActive()) {
            long started = System.nanoTime();
            try {
                getProxy().getGrid()
                    .postEvent(new MENetworkCraftingPatternChange(this, getActionableNode()));
                patternsChanged = false;
            } catch (GridAccessException ignored) {} finally {
                for (TakeoverTask task : tasks)
                    if (task.state == State.PLANNING) task.trace.record(Span.PATTERN_EVENT, started);
            }
        }
        if (timer % 5 != 0) return;
        tickTasks(controller());
    }

    /** Only the open confirmation container drives planning; no machine tick submits a preview. */
    public void updatePreview(TakeoverTask task, BaseActionSource source) {
        if (task(task.id) != task || task.state != State.PLANNING) return;
        long started = System.nanoTime();
        try {
            GTRecipe recipe;
            long lookup = System.nanoTime();
            try {
                recipe = TakeoverRecipes.find(task.recipe);
            } finally {
                task.trace.record(Span.RECIPE_LOOKUP, lookup);
            }
            if (recipe == null) {
                fail(task, "recipe_changed");
                return;
            }
            IGrid grid = getProxy().getGrid();
            if (task.calculationGrid != null && task.calculationGrid != grid) {
                resetPlan(task);
                task.route = Route.UNDECIDED;
                patternsChanged = true;
            }
            task.calculationGrid = grid;
            // Choose the route even with a pending rebuild, so it can publish the correct pattern once.
            boolean routeReady = prepareRoute(task, grid);
            if (patternsChanged) {
                task.trace.waiting("pattern-event-pending");
                return;
            }
            if (!routeReady) return;
            long now = getBaseMetaTileEntity().getWorld()
                .getTotalWorldTime();
            if (task.future == null) {
                task.calculationStarted = now;
                task.trace.begin();
                long begin = System.nanoTime();
                try {
                    task.future = getProxy().getCrafting()
                        .beginCraftingJob(
                            getBaseMetaTileEntity().getWorld(),
                            grid,
                            source,
                            requestedOutput(task),
                            null);
                } finally {
                    task.trace.record(Span.BEGIN_JOB, begin);
                }
                task.trace.scheduled(task.future);
            }
            if (task.future != null) {
                if (task.future.isDone()) task.trace.calculated();
                else {
                    task.trace.waiting("ae-calculating");
                    if (now - task.calculationStarted > 1200) fail(task, "timeout");
                }
            }
        } catch (Exception e) {
            fail(task, "resources");
            TenkeiTech.LOG.warn("[GTTakeover] Could not calculate task {}", task.id, e);
        } finally {
            task.trace.record(Span.PREVIEW_UPDATE, started);
        }
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    public boolean submitPreview(TakeoverTask task, ICraftingJob plan, ICraftingCPU cpu, BaseActionSource source,
        boolean followCraft) {
        if (rejectUnhealthy(task.previewPlayer)) return false;
        if (task.previewPlayer == null) return reject(task, "rejected");
        if (task(task.id) != task || task.state != State.PLANNING
            || plan == null
            || plan.isSimulation()
            || task.future == null
            || !task.future.isDone()) return reject(task, task.error.isEmpty() ? "plan_changed" : task.error);
        TakeoverOrder order = (TakeoverOrder) task;
        List<IAEStack<?>> catalysts;
        try {
            if (order.plannedGrid != getProxy().getGrid()) return reject(task, "plan_changed");
            catalysts = TakeoverCatalysts.forOrder(order);
            TakeoverPlanner check = new TakeoverPlanner(
                getProxy(),
                machineSource(),
                order.previewPlayer,
                recipePreferences,
                controller(),
                order);
            for (NBTTagCompound key : order.patterns.values()) {
                GTRecipe recipe = TakeoverRecipes.find(key);
                if (recipe == null) throw new TakeoverPlanner.Failure("recipe_changed");
                check.checkVoltage(recipe);
                check.checkCatalysts(recipe);
            }
            checkOutputSpace(order, controller());
            if (TakeoverRecipes.find(task.recipe) == null) return reject(task, "recipe_changed");
            if (patternsChanged || !prepareRoute(task, getProxy().getGrid())
                || task.future == null
                || task.future.get() != plan) return reject(task, task.error.isEmpty() ? "plan_changed" : task.error);
        } catch (TakeoverPlanner.Failure failure) {
            failure.rejectPlayer(task.previewPlayer);
            return false;
        } catch (GridAccessException e) {
            return reject(task, "offline");
        } catch (Exception e) {
            fail(task, "resources");
            return reject(task, "resources");
        }
        List<IAEStack<?>> reserved = new ArrayList<>();
        try {
            for (IAEStack<?> wanted : catalysts) {
                IMEMonitor monitor = getProxy().getStorage()
                    .getMEMonitor(wanted.getStackType());
                IAEStack<?> real = monitor.extractItems(wanted.copy(), Actionable.MODULATE, machineSource());
                // Include every known extracted remainder, even an unexpected partial result, in rollback.
                if (real != null && real.getStackSize() > 0) reserved.add(real);
                if (real == null || real.getStackSize() != 1 || !wanted.isSameType(real)) return rollbackReservation(
                    order,
                    reserved,
                    "missing_catalyst",
                    TakeoverCatalysts.displayName(wanted));
            }
            // Reserve catalysts before AE takes consumables, including when they share the same identity.
            ICraftingLink link = getProxy().getCrafting()
                .submitJob(plan, this, cpu, true, source, followCraft);
            if (link == null) return rollbackReservation(order, reserved, "cpu_unavailable");
            order.borrowed.addAll(reserved);
            reserved.clear();
            task.link = link;
            task.future = null;
            task.state = State.WAITING;
            markDirty();
            return true;
        } catch (GridAccessException e) {
            return rollbackReservation(order, reserved, "offline");
        } catch (RuntimeException e) {
            order.borrowed.addAll(reserved);
            quarantine(task, "submission", e);
            return reject(task, "quarantined");
        }
    }

    private boolean rollbackReservation(TakeoverOrder order, List<IAEStack<?>> reserved, String reason,
        Object... arguments) {
        // Attach before returning: even an unknown poweredInsert result must retain the complete evidence.
        order.borrowed.addAll(reserved);
        reserved.clear();
        drain(order, order.borrowed);
        if (order.state != State.QUARANTINED && !order.borrowed.isEmpty()) fail(order, reason);
        TakeoverNetwork.notice(order.previewPlayer, reason, arguments);
        return false;
    }

    protected static void resetPlan(TakeoverTask task) {
        if (task.future != null) {
            task.trace.reset();
            task.future.cancel(true);
        }
        task.future = null;
    }

    private boolean prepareRoute(TakeoverTask task, IGrid grid) throws GridAccessException {
        long started = System.nanoTime();
        try {
            return resolveRoute(task, grid);
        } finally {
            task.trace.record(Span.ROUTE, started);
        }
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    protected boolean drain(TakeoverTask task, List<IAEStack<?>> list) {
        if (!isActive()) return list.isEmpty();
        for (Iterator<IAEStack<?>> it = list.iterator(); it.hasNext();) {
            IAEStack<?> material = it.next();
            try {
                IMEMonitor monitor = getProxy().getStorage()
                    .getMEMonitor(material.getStackType());
                IAEStack<?> remainder = Platform
                    .poweredInsert(getProxy().getEnergy(), monitor, material.copy(), machineSource());
                if (remainder != null && (!material.isSameType(remainder) || remainder.getStackSize() < 0
                    || remainder.getStackSize() > material.getStackSize()))
                    throw new IllegalStateException("Invalid ME remainder");
                if (remainder == null || remainder.getStackSize() == 0) it.remove();
                else material.setStackSize(remainder.getStackSize());
                markDirty();
            } catch (GridAccessException e) {
                return false;
            } catch (RuntimeException e) {
                quarantine(task, "return", e);
                return false;
            }
        }
        return list.isEmpty();
    }

    protected void fail(TakeoverTask task, String error) {
        task.trace.finish("failed:" + error);
        if (task.future != null) task.future.cancel(true);
        task.future = null;
        if (task.link != null && !task.link.isDone() && !task.link.isCanceled()) task.link.cancel();
        task.state = State.FAILED;
        task.error = error;
        markDirty();
        patternsChanged = true;
    }

    protected void quarantine(TakeoverTask task, String phase, Exception exception) {
        task.trace.finish("quarantined:" + phase);
        task.state = State.QUARANTINED;
        task.error = phase;
        patternsChanged = true;
        markDirty();
        try {
            com.tenkeitech.takeover.TakeoverQuarantine.record(this, task.save());
        } catch (RuntimeException ledgerFailure) {
            TenkeiTech.LOG
                .error("[GTTakeover] Could not duplicate quarantine evidence; tile retains it", ledgerFailure);
        }
        TenkeiTech.LOG.error(
            "[GTTakeover] Task {} has an unknown {} result; automatic execution/refunds stopped",
            task.id,
            phase,
            exception);
    }

    protected List<List<IAEStack<?>>> materialLedgers(TakeoverOrder order) {
        List<List<IAEStack<?>>> ledgers = new ArrayList<>();
        ledgers.add(order.borrowed);
        for (ExecutionStep step : order.steps) ledgers.add(step.inputs);
        return ledgers;
    }

    protected boolean refund(TakeoverOrder task) {
        for (List<IAEStack<?>> ledger : materialLedgers(task)) {
            if (task.state == State.QUARANTINED || !drain(task, ledger)) return false;
        }
        return true;
    }

    protected boolean settled(TakeoverOrder task) {
        return (task.state == State.DONE || task.state == State.FAILED) && materialLedgers(task).stream()
            .allMatch(List::isEmpty);
    }

    public void quarantineUntrackedProcessing(MTEMultiBlockBase c) {
        if (controller() != c) return;
        for (TakeoverOrder order : tasks) if (isLiveOrder(order) && order.steps.stream()
            .anyMatch(step -> step.state == State.READY && step.remainingCrafts > 0)) {
                quarantine(
                    order,
                    "processing",
                    new IllegalStateException(
                        "Untracked takeover processing: " + c.getClass()
                            .getName()));
                return;
            }
    }

    public Optional<IDualInputInventory> getFirstNonEmptyInventory() {
        Iterator<? extends IDualInputInventory> iterator = inventories();
        return iterator.hasNext() ? Optional.of(iterator.next()) : Optional.empty();
    }

    public boolean supportsFluids() {
        return true;
    }

    public ItemStack getCrafterIcon() {
        return getStackForm(1);
    }

    public ItemStack[] getSharedItems() {
        return new ItemStack[0];
    }

    public void securityBreak() {}

    public void saveNBTData(NBTTagCompound root) {
        super.saveNBTData(root);
        getProxy().writeToNBT(root);
        if (preserved != null) {
            root.setTag("tenkeitechTakeover", preserved.copy());
            return;
        }
        NBTTagCompound n = new NBTTagCompound();
        n.setInteger("schema", 5);
        n.setBoolean("full", isFullTakeover());
        savePreferences(n);
        NBTTagList queue = new NBTTagList();
        for (TakeoverTask task : tasks) if (task.state != State.PLANNING) queue.appendTag(task.save());
        n.setTag("tasks", queue);
        root.setTag("tenkeitechTakeover", n);
    }

    protected void savePreferences(NBTTagCompound data) {
        NBTTagCompound preferences = new NBTTagCompound();
        recipePreferences.forEach(preferences::setString);
        data.setInteger("recipeHashVersion", TakeoverRecipes.HASH_VERSION);
        data.setTag("recipePreferences", preferences);
    }

    protected void loadPreferences(NBTTagCompound data) {
        recipePreferences.clear();
        // Preferences contain only hashes, so an older lossy encoding cannot be migrated safely.
        if (data.getInteger("recipeHashVersion") != TakeoverRecipes.HASH_VERSION) return;
        NBTTagCompound preferences = data.getCompoundTag("recipePreferences");
        if (preferences.func_150296_c()
            .size() > 4096) throw new IllegalArgumentException("Oversized recipe preferences");
        for (Object raw : preferences.func_150296_c()) {
            String output = (String) raw, recipe = preferences.getString(output);
            if (!output.matches("[0-9a-f]{64}") || !recipe.matches("[0-9a-f]{64}"))
                throw new IllegalArgumentException("Invalid recipe preference");
            recipePreferences.put(output, recipe);
        }
    }

    public void loadNBTData(NBTTagCompound root) {
        super.loadNBTData(root);
        if (root.hasKey("proxy")) getProxy().readFromNBT(root);
        tasks.clear();
        NBTTagCompound n = root.getCompoundTag("tenkeitechTakeover");
        if (!root.hasKey("tenkeitechTakeover")) return;
        if (n.getInteger("schema") != 5 || n.getBoolean("full") != isFullTakeover()
            || n.getTagList("tasks", 10)
                .tagCount() > 32) {
            preserved = (NBTTagCompound) n.copy();
            return;
        }
        NBTTagList queue = n.getTagList("tasks", 10);
        try {
            loadPreferences(n);
            for (int i = 0; i < queue.tagCount(); i++) {
                TakeoverOrder task = loadTask(queue.getCompoundTagAt(i));
                // Unsubmitted plans belong to a GUI session and must never resume without the player's Start action.
                if (task.state == State.PLANNING) continue;
                if (hasTask(task.id)) throw new IllegalArgumentException("Duplicate task");
                if (task.link != null)
                    for (TakeoverTask previous : tasks) if (previous.link != null && previous.link.getCraftingID()
                        .equals(task.link.getCraftingID())) throw new IllegalArgumentException("Duplicate AE job link");
                tasks.add(task);
            }
        } catch (RuntimeException e) {
            preserved = (NBTTagCompound) n.copy();
            tasks.clear();
            TenkeiTech.LOG.error("[GTTakeover] Invalid saved ledger preserved; hub quarantined", e);
        }
        patternsChanged = true;
    }

    public void onBlockDestroyed() {
        if (getBaseMetaTileEntity() == null || !getBaseMetaTileEntity().isServerSide()) {
            super.onBlockDestroyed();
            return;
        }
        if (preserved != null) com.tenkeitech.takeover.TakeoverQuarantine.record(this, preserved);
        for (TakeoverOrder task : tasks) if (task.state != State.QUARANTINED) {
            fail(task, "removed");
            refund(task);
            if (task.state == State.QUARANTINED) continue;
            for (List<IAEStack<?>> ledger : materialLedgers(task)) dropItems(ledger);
            if (!settled(task)) com.tenkeitech.takeover.TakeoverQuarantine.record(this, task.save());
        }
        super.onBlockDestroyed();
    }

    private void dropItems(List<IAEStack<?>> list) {
        for (Iterator<IAEStack<?>> it = list.iterator(); it.hasNext();) {
            IAEStack<?> s = it.next();
            while (s.getStackSize() > 0) {
                ItemStack drop;
                long amount;
                if (s instanceof IAEItemStack item) {
                    drop = item.getItemStack();
                    amount = Math.min(s.getStackSize(), drop.getMaxStackSize());
                    drop.stackSize = (int) amount;
                } else if (s instanceof IAEFluidStack fluid) {
                    FluidStack contents = fluid.getFluidStack();
                    amount = s.getStackSize();
                    contents.amount = (int) amount;
                    drop = com.glodblock.github.common.item.ItemFluidPacket.newStack(contents);
                } else break;
                if (drop == null || !getBaseMetaTileEntity().getWorld()
                    .spawnEntityInWorld(
                        new EntityItem(
                            getBaseMetaTileEntity().getWorld(),
                            getBaseMetaTileEntity().getXCoord() + .5,
                            getBaseMetaTileEntity().getYCoord() + .5,
                            getBaseMetaTileEntity().getZCoord() + .5,
                            drop)))
                    break;
                s.decStackSize(amount);
                markDirty();
            }
            if (s.getStackSize() == 0) it.remove();
        }
    }

    @Override
    public boolean onRightclick(IGregTechTileEntity tile, EntityPlayer player) {
        openGui(player);
        return true;
    }

    @Override
    protected boolean useMui2() {
        return true;
    }

    @Override
    protected boolean forceUseMui2() {
        return true;
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        return new MTEGTTakeoverHubGui(this).build(data, sync, settings);
    }

    @Override
    public void getWailaNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, int x, int y,
        int z) {
        tag.setTag("tenkeitechTakeover", displayData());
    }

    public static final int DISPLAY_TASK_LIMIT = 3;

    /** Bounded server snapshot shared by Waila and the local GUI. */
    public NBTTagCompound displayData() {
        NBTTagCompound info = new NBTTagCompound();
        MTEMultiBlockBase machine = controller();
        info.setInteger("count", tasks.size());
        info.setString("fault", healthError());
        if (info.getString("fault")
            .equals("machine_shutdown")) {
            String detail = shutdownDetail(machine);
            if (!detail.isEmpty()) info.setString("faultDetail", detail);
        }
        NBTTagList queue = new NBTTagList();
        for (int index = 0; index < Math.min(DISPLAY_TASK_LIMIT, tasks.size()); index++) {
            TakeoverOrder task = tasks.get(index);
            NBTTagCompound entry = new NBTTagCompound();
            GTRecipe recipe = TakeoverRecipes.find(task.recipe);
            if (recipe != null) {
                ItemStack output = recipe.mOutputs[0].copy();
                entry.setInteger("amount", output.stackSize);
                output.stackSize = 1;
                entry.setTag("output", output.writeToNBT(new NBTTagCompound()));
            }
            entry.setString(
                "state",
                task.state.name()
                    .toLowerCase(java.util.Locale.ROOT));
            entry.setBoolean("cancelled", task.state == State.FAILED && task.error.equals("cancelled"));
            long remaining = 0;
            boolean ready = false;
            for (ExecutionStep step : task.steps) {
                remaining += step.remainingCrafts;
                ready |= step.state == State.READY && step.remainingCrafts > 0;
            }
            entry.setInteger("steps", task.steps.size());
            entry.setLong("remaining", remaining);
            if (task.state == State.WAITING) entry.setString(
                "state",
                machine != null && machine.mMaxProgresstime > 0 ? "running" : ready ? "ready" : "waiting");
            queue.appendTag(entry);
        }
        info.setTag("queue", queue);
        return info;
    }

    @Override
    public void getWailaBody(ItemStack itemStack, List<String> tip, IWailaDataAccessor accessor,
        IWailaConfigHandler config) {
        NBTTagCompound info = accessor.getNBTData()
            .getCompoundTag("tenkeitechTakeover");
        tip.add(
            StatCollector.translateToLocalFormatted("tenkeitech.waila.gt_takeover.queue", info.getInteger("count")));
        NBTTagList queue = info.getTagList("queue", 10);
        if (!info.getString("fault")
            .isEmpty()) tip.add(faultDisplayLine(info));
        for (int index = 0; index < Math.min(DISPLAY_TASK_LIMIT, queue.tagCount()); index++)
            tip.add(queueDisplayLine(info, index));
    }

    /** Client-localized row; missing rows are blank so removed tasks disappear from the GUI. */
    public static String queueDisplayLine(NBTTagCompound info, int index) {
        NBTTagList queue = info.getTagList("queue", 10);
        if (index < 0 || index >= DISPLAY_TASK_LIMIT || index >= queue.tagCount()) return "";
        NBTTagCompound entry = queue.getCompoundTagAt(index);
        ItemStack output = ItemStack.loadItemStackFromNBT(entry.getCompoundTag("output"));
        String state = StatCollector.translateToLocal(
            entry.getBoolean("cancelled") ? "tenkeitech.waila.gt_takeover.cancelled"
                : "tenkeitech.gui.gt_takeover.state." + entry.getString("state"));
        return (index + 1) + ". "
            + (output == null ? "?" : output.getDisplayName() + " ×" + entry.getInteger("amount"))
            + " / "
            + state
            + (entry.getInteger("steps") > 0 ? StatCollector.translateToLocalFormatted(
                "tenkeitech.gui.gt_takeover.steps",
                entry.getInteger("steps"),
                entry.getLong("remaining")) : "");
    }

    public static String faultDisplayLine(NBTTagCompound info) {
        String fault = info.getString("fault");
        return fault.isEmpty() ? ""
            : "\u00a7c" + StatCollector.translateToLocal("tenkeitech.gui.gt_takeover." + fault)
                + (info.getString("faultDetail")
                    .isEmpty() ? "" : ": " + info.getString("faultDetail"));
    }
}
