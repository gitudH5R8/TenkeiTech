/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import appeng.api.config.Actionable;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import gregtech.api.enums.GTValues;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;

/** Bounded server-thread expansion. Stock is reserved across branches; only missing uncraftable inputs expand. */
public final class TakeoverPlanner {

    public static final int MAX_DEPTH = 16, MAX_PATTERNS = 64;
    private final AENetworkProxy proxy;
    private final BaseActionSource source;
    private final EntityPlayer player;
    private final World world;
    private final Map<String, String> preferences;
    private final int tier;
    private final Map<OutputKey, Node> nodes = new HashMap<>();
    private final List<Stock> stock = new ArrayList<>();
    private final List<ChatComponentTranslation> autoRecipeMessages = new ArrayList<>();
    private final TakeoverOrder order;

    public TakeoverPlanner(AENetworkProxy proxy, BaseActionSource source, EntityPlayer player,
        Map<String, String> preferences, MTEMultiBlockBase machine, TakeoverOrder order) {
        this.proxy = proxy;
        this.source = source;
        this.player = player;
        this.world = player == null ? machine.getBaseMetaTileEntity()
            .getWorld() : player.worldObj;
        this.preferences = preferences;
        this.tier = machineTier(machine);
        this.order = order;
    }

    /** Same scanner Power Tier policy as the fixed-template bus, including hatchless wireless machines. */
    public static int machineTier(MTEMultiBlockBase machine) {
        if (machine.mEnergyHatches.isEmpty() && machine.getExoticEnergyHatches()
            .isEmpty()) return -1;
        long power = machine.getExoticEnergyHatches()
            .isEmpty() ? machine.getMaxInputVoltage() : machine.getMaxInputEu();
        int tier = power > 0 ? GTUtility.getTier(power) : 0;
        return tier <= 0 ? -1 : tier;
    }

    public void expand() throws GridAccessException {
        GTRecipe top = TakeoverRecipes.find(order.recipe);
        if (top == null) throw new Failure("recipe_changed");
        checkVoltage(top);
        Node root = new Node(order.id, top);
        nodes.put(new OutputKey(top.mOutputs[0]), root);
        order.patterns.put(order.id, order.recipe);
        order.limits.put(order.id, 1L);
        Set<OutputKey> ancestors = new HashSet<>();
        ancestors.add(new OutputKey(top.mOutputs[0]));
        expandInputs(top, 1, 0, ancestors);
        for (IAEStack<?> catalyst : TakeoverCatalysts.forOrder(order)) checkCatalyst(catalyst);
        order.expanded = true;
        order.plannedGrid = proxy.getGrid();
    }

    /** Called only after expansion and output-space validation both succeed. */
    public void sendAutoRecipeMessages() {
        if (player != null) for (ChatComponentTranslation message : autoRecipeMessages) player.addChatMessage(message);
        autoRecipeMessages.clear();
    }

    private void expandInputs(GTRecipe recipe, long crafts, int depth, Set<OutputKey> ancestors)
        throws GridAccessException {
        TakeoverPattern pattern = new TakeoverPattern(order.id, TakeoverRecipes.key(recipe));
        for (IAEStack<?> input : pattern.getCondensedAEInputs()) {
            long demand = multiply(input.getStackSize(), crafts);
            Stock present = stock(input);
            long supplied = Math.min(Math.max(0, present.available - present.reserved), demand);
            present.reserved = Math.addExact(present.reserved, supplied);
            long missing = demand - supplied;
            if (missing == 0 || installed(input)) continue;
            if (!(input instanceof IAEItemStack item)) continue; // The assembler family has no fluid outputs.
            OutputKey output = new OutputKey(item.getItemStack());
            List<GTRecipe> candidates = TakeoverRecipes.producing(output);
            if (candidates.isEmpty()) continue; // Native AE missing-material preview remains available.
            if (ancestors.contains(output)) throw new Failure(
                "recipe_cycle",
                item.getItemStack()
                    .getDisplayName());
            if (depth >= MAX_DEPTH) throw new Failure("depth_limit", MAX_DEPTH);
            Node node = nodes.get(output);
            if (node == null) {
                if (order.patterns.size() >= MAX_PATTERNS) throw new Failure("pattern_limit", MAX_PATTERNS);
                GTRecipe selected = select(output, candidates, missing);
                node = new Node(
                    UUID.randomUUID()
                        .toString(),
                    selected);
                nodes.put(output, node);
                order.patterns.put(node.id, TakeoverRecipes.key(selected));
                if (candidates.size() > 1) autoRecipeMessages.add(
                    new ChatComponentTranslation(
                        "tenkeitech.gui.gt_takeover.auto_recipe",
                        selected.mOutputs[0].getDisplayName(),
                        TakeoverRecipes.hash(TakeoverRecipes.key(selected))
                            .substring(0, 8),
                        selected.mEUt));
            }
            node.required = Math.addExact(node.required, missing);
            long size = node.recipe.mOutputs[0].stackSize;
            long craftsNeeded = node.required / size + (node.required % size == 0 ? 0 : 1);
            long additional = craftsNeeded - node.crafts;
            if (additional <= 0) continue;
            node.crafts = craftsNeeded;
            order.limits.put(node.id, craftsNeeded);
            ancestors.add(output);
            expandInputs(node.recipe, additional, depth + 1, ancestors);
            ancestors.remove(output);
        }
    }

    private GTRecipe select(OutputKey output, List<GTRecipe> candidates, long missing) throws GridAccessException {
        List<GTRecipe> supported = new ArrayList<>();
        Map<GTRecipe, Double> coverage = new HashMap<>();
        for (GTRecipe recipe : candidates) if (supportsVoltage(recipe)) {
            supported.add(recipe);
            long count = missing / recipe.mOutputs[0].stackSize + (missing % recipe.mOutputs[0].stackSize == 0 ? 0 : 1);
            double score = 0;
            IAEStack<?>[] inputs = new TakeoverPattern(order.id, TakeoverRecipes.key(recipe)).getCondensedAEInputs();
            for (IAEStack<?> input : inputs) {
                Stock present = stock(input);
                score += Math.min(
                    1.0,
                    (double) Math.max(0, present.available - present.reserved) / multiply(input.getStackSize(), count));
            }
            coverage.put(recipe, inputs.length == 0 ? 1.0 : score / inputs.length);
        }
        if (supported.isEmpty()) {
            checkVoltage(
                candidates.stream()
                    .min(Comparator.comparingInt(recipe -> recipe.mEUt))
                    .get());
            throw new Failure("recipe_changed");
        }
        String preferred = preferences.get(output.value);
        for (GTRecipe recipe : supported) if (TakeoverRecipes.hash(TakeoverRecipes.key(recipe))
            .equals(preferred)) return recipe;
        // Phase 2 can replace this policy through the persisted OutputKey -> RecipeHash preference map.
        supported.sort(
            Comparator.<GTRecipe>comparingDouble(coverage::get)
                .reversed()
                .thenComparingInt(recipe -> recipe.mEUt)
                .thenComparing(recipe -> TakeoverRecipes.hash(TakeoverRecipes.key(recipe))));
        return supported.get(0);
    }

    public boolean supportsVoltage(GTRecipe recipe) {
        return tier < 0 || GTUtility.getTier(recipe.mEUt) <= tier;
    }

    public void checkVoltage(GTRecipe recipe) {
        if (!supportsVoltage(recipe)) throw new Failure(
            "voltage",
            recipe.mOutputs[0].getDisplayName(),
            recipe.mEUt,
            GTValues.VN[GTUtility.getTier(recipe.mEUt)],
            GTValues.V[Math.min(tier, GTValues.V.length - 1)],
            GTValues.VN[Math.min(tier, GTValues.VN.length - 1)]);
    }

    public void checkCatalysts(GTRecipe recipe) throws GridAccessException {
        for (IAEStack<?> catalyst : TakeoverCatalysts.forRecipe(recipe)) checkCatalyst(catalyst);
    }

    private void checkCatalyst(IAEStack<?> catalyst) throws GridAccessException {
        if (stock(catalyst).available < 1)
            throw new Failure("missing_catalyst", TakeoverCatalysts.displayName(catalyst));
    }

    private boolean installed(IAEStack<?> input) throws GridAccessException {
        for (appeng.api.networking.crafting.ICraftingPatternDetails pattern : proxy.getCrafting()
            .getCraftingFor(input, null, 0, world)) if (!(pattern instanceof TakeoverPattern)) return true;
        return false;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private Stock stock(IAEStack<?> input) throws GridAccessException {
        for (Stock cached : stock) if (cached.identity.isSameType(input)) return cached;
        appeng.api.storage.IMEMonitor monitor = proxy.getStorage()
            .getMEMonitor(input.getStackType());
        IAEStack<?> available = monitor.extractItems(
            input.copy()
                .setStackSize(Long.MAX_VALUE),
            Actionable.SIMULATE,
            source);
        Stock cached = new Stock(input.copy(), available == null ? 0 : available.getStackSize());
        stock.add(cached);
        return cached;
    }

    private static long multiply(long a, long b) {
        try {
            return Math.multiplyExact(a, b);
        } catch (ArithmeticException e) {
            throw new Failure("demand_overflow");
        }
    }

    private static final class Node {

        final String id;
        final GTRecipe recipe;
        long required, crafts;

        Node(String id, GTRecipe recipe) {
            this.id = id;
            this.recipe = recipe;
        }
    }

    private static final class Stock {

        final IAEStack<?> identity;
        final long available;
        long reserved;

        Stock(IAEStack<?> identity, long available) {
            this.identity = identity;
            this.available = available;
        }
    }

    public static final class Failure extends RuntimeException {

        public final String key;
        public final Object[] arguments;

        public Failure(String key, Object... arguments) {
            super(key);
            this.key = key;
            this.arguments = arguments;
        }

        public void notifyPlayer(EntityPlayer player) {
            if (player != null)
                player.addChatMessage(new ChatComponentTranslation("tenkeitech.gui.gt_takeover." + key, arguments));
        }

        public void rejectPlayer(EntityPlayer player) {
            TakeoverNetwork.notice(player, key, arguments);
        }
    }
}
