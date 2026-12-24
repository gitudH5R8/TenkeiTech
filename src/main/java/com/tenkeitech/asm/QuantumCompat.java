/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.asm;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.launchwrapper.Launch;

import org.apache.logging.log4j.LogManager;
import org.spongepowered.asm.lib.ClassReader;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.lib.tree.LdcInsnNode;
import org.spongepowered.asm.lib.tree.MethodInsnNode;
import org.spongepowered.asm.lib.tree.MethodNode;

/** Read-only, fixed bytecode contracts. Does not load optional classes or generate bridge methods. */
public final class QuantumCompat {

    private static final String AE = "appeng/";
    private static final String CRAFT = AE + "api/networking/crafting/";
    private static final String MEDIUM = CRAFT + "ICraftingMedium";
    private static final String CPU = AE + "me/cluster/implementations/CraftingCPUCluster";
    private static final String PUSH = "(L" + CRAFT
        + "ICraftingPatternDetails;Lnet/minecraft/inventory/InventoryCrafting;)Z";
    private static final String SUBMIT = "(L" + AE
        + "api/networking/IGrid;L"
        + CRAFT
        + "ICraftingJob;L"
        + AE
        + "api/networking/security/BaseActionSource;L"
        + CRAFT
        + "ICraftingRequester;)L"
        + CRAFT
        + "ICraftingLink;";

    private QuantumCompat() {}

    public static boolean supportsECOCraftConfirm() {
        final String tracker = "cn/dancingsnow/neoecoae/platform/ae2/crafting/confirm/ECOCraftConfirmTracker";
        final String session = "cn/dancingsnow/neoecoae/platform/ae2/crafting/confirm/ECOCraftConfirmSession";
        final String update = "(Lnet/minecraft/entity/player/EntityPlayerMP;L" + tracker + "$Tracked;)V";
        final String planningFailed = "(Ljava/util/function/Supplier;)V";
        return inspect("ECO crafting confirmation", contract -> {
            contract.staticMethod(tracker, "update", update);
            contract.staticMethod(tracker, "start", "(Lnet/minecraft/entity/player/EntityPlayerMP;IZZJ)V");
            contract.staticMethod(tracker, "startBigOrder", "(Lnet/minecraft/entity/player/EntityPlayerMP;IZJ)V");
            contract.staticMethod(
                tracker,
                "isCurrentReport",
                "(Lnet/minecraft/entity/player/EntityPlayerMP;IJLjava/lang/Object;)Z");
            contract.method(session, "planningFailed", planningFailed, true);
            contract
                .callSite(tracker, "update", update, Opcodes.INVOKEVIRTUAL, session, "planningFailed", planningFailed);
        });
    }

    public static void addECOMixins(List<String> mixins) {
        String root = "cn/dancingsnow/neoecoae/";
        String logic = root + "crafting/execution/ECOCraftingCPULogic";
        String executor = root + "crafting/execution/ECOVanillaCraftingExecutor";
        String nativeCpu = root + "platform/ae2/crafting/nativecpu/NativeECOCpu";
        inspect("ECO", contract -> {
            contract.extendsClass(nativeCpu, CPU);
            contract.method(nativeCpu, "submitJob", SUBMIT, true);
            contract.method(nativeCpu, "getLastCraftingLink", "()L" + CRAFT + "ICraftingLink;", true);
            contract
                .method(nativeCpu, "trackRequester", "(L" + AE + "api/networking/security/BaseActionSource;)V", true);
            contract.method(nativeCpu, "writeTracking", "(Lnet/minecraft/nbt/NBTTagCompound;)V", true);
            contract.method(nativeCpu, "readTracking", "(Lnet/minecraft/nbt/NBTTagCompound;)V", true);
            contract
                .method(nativeCpu, "getActionSource", "()L" + AE + "api/networking/security/BaseActionSource;", true);
            contract.method(logic, "nativeCPU", "()L" + CRAFT + "ICraftingCPU;", true);
            contract.method(
                logic,
                "tickCraftingLogic",
                "(L" + AE
                    + "api/networking/energy/IEnergyGrid;L"
                    + root
                    + "platform/ae2/crafting/ICraftingService;L"
                    + root
                    + "platform/ae2/grid/GridView;)V",
                false);
            contract.method(
                executor,
                "isFinalPattern",
                "(L" + root + "crafting/execution/ExecutingCraftingJob;L" + CRAFT + "ICraftingPatternDetails;)Z",
                false);
            contract.staticMethod(
                root + "crafting/execution/ECOCraftingDispatchAccounting",
                "isFakeCraftingDispatch",
                "(L" + root
                    + "crafting/execution/ECOCraftingDispatchRequest;L"
                    + root
                    + "platform/ae2/crafting/ICraftingProvider;)Z");
            contract.pushSite(executor, "executeCrafting");
            String[] dispatchMixins = ecoDispatchMixins(contract, root);
            Collections.addAll(
                mixins,
                "eco.ECONativeCpuMixin",
                "eco.ECOCraftingCPUMixin",
                "eco.ECODispatchAccountingMixin",
                "eco.ECOVanillaExecutorMixin");
            Collections.addAll(mixins, dispatchMixins);
        });
    }

    private static String[] ecoDispatchMixins(Contract contract, String root) {
        String platform = root + "platform/ae2/crafting/";
        String execution = root + "crafting/execution/";
        String provider = platform + "NativeCraftingProvider";
        String batch = platform + "ECONativeBatchDispatch";
        String ramp = batch + "$Ramp";
        String push = "(L" + MEDIUM + ";L" + CRAFT + "ICraftingPatternDetails;Lappeng/util/inv/MEInventoryCrafting;)Z";
        int direct = contract
            .countCalls(provider, "pushPattern", null, Opcodes.INVOKEINTERFACE, MEDIUM, "pushPattern", PUSH);
        int delegated = contract.countCalls(provider, "pushPattern", null, Opcodes.INVOKESTATIC, batch, "push", push);
        if (direct == 1 && delegated == 0) return new String[] { "eco.ECONativeProviderMixin" };
        if (direct != 0 || delegated != 1)
            throw new IllegalStateException("changed call site: " + provider + ".pushPattern");
        contract.staticMethod(batch, "push", push);
        contract.callSite(batch, "push", push, Opcodes.INVOKEINTERFACE, MEDIUM, "pushPattern", PUSH);
        if (!contract.hasMethod(ramp, "begin", "(JZ)J", true))
            return new String[] { "eco.ECONativeBatchDispatchMixin" };

        String counters = "[L" + root + "platform/ae2/key/KeyCounter;";
        contract.staticMethod(batch, "copyLimit", "(" + counters + ")J");
        contract.longConstants(batch, "copyLimit", "(" + counters + ")J", 16_384L, 1);
        contract.method(provider, "nativeMedium", "()L" + MEDIUM + ";", true);
        contract.instanceField(ramp, "limited", "Z");
        contract.instanceField(ramp, "nextGrowTick", "J");
        contract.method(ramp, "offer", "(J)J", true);
        String record = "(JL" + batch + "$Visit;J)Z";
        contract.method(ramp, "record", record, true);
        contract.longConstants(ramp, "begin", "(JZ)J", 16_384L, 2);
        contract.longConstants(ramp, "offer", "(J)J", 16_384L, 1);
        contract.longConstants(ramp, "record", record, 16_384L, 2);
        contract.method(
            execution + "ECOProcessingPatternDispatcher",
            "tryScaledDispatch",
            "(L" + execution
                + "ECOCraftingDispatchRequest;L"
                + platform
                + "ICraftingProvider;L"
                + execution
                + "ECOBatchDispatchPlanning$Prepared;JL"
                + execution
                + "ECOProcessingPatternDispatcher$ProbeState;L"
                + execution
                + "ECOCraftingDispatchBudget;DL"
                + AE
                + "api/networking/energy/IEnergyGrid;Ljava/util/function/Consumer;L"
                + execution
                + "ECOCraftingProviderDispatcher$ECOCraftingNormalPush;)L"
                + execution
                + "ECOCraftingDispatchResult;",
            false);
        contract.method(
            execution + "ECOVanillaCraftingExecutor",
            "tryBatchPush",
            "(L" + execution
                + "ExecutingCraftingJob;L"
                + platform
                + "NativePatternDetails;L"
                + MEDIUM
                + ";L"
                + ramp
                + ";JJL"
                + AE
                + "api/networking/energy/IEnergyGrid;L"
                + AE
                + "me/cache/CraftingGridCache;Lnet/minecraft/world/World;)J",
            false);
        return new String[] { "eco.ECONativeBatchDispatchMixin", "eco.ECONativeBatchLimitMixin",
            "eco.ECONativeBatchRampMixin", "eco.ECONativeBatchProviderMixin", "eco.ECOProcessingBatchMixin",
            "eco.ECOVanillaBatchMixin" };
    }

    public static boolean supportsGTNL() {
        String owner = "com/science/gtnl/common/machine/multiblock/QuantumComputer";
        String cpu = "com/science/gtnl/utils/ECraftingCPUCluster";
        return inspect("GTNL", contract -> {
            contract.extendsClass(cpu, CPU);
            contract.method(owner, "forEachCPU", "(Ljava/util/function/Consumer;)V", true);
            contract.method(cpu, "setVirtualCPUOwner", "(L" + owner + ";)V", true);
            contract.method(cpu, "submitJob", SUBMIT, true);
        });
    }

    private static boolean inspect(String name, java.util.function.Consumer<Contract> checks) {
        try {
            checks.accept(new Contract());
            return true;
        } catch (RuntimeException failure) {
            LogManager.getLogger("TenkeiTech")
                .warn("Skipping optional {} quantum CPU support: {}", name, failure.getMessage());
            return false;
        }
    }

    private static final class Contract {

        private final Map<String, ClassNode> classes = new HashMap<>();

        ClassNode node(String owner) {
            return classes.computeIfAbsent(owner, name -> {
                try {
                    byte[] bytes = Launch.classLoader.getClassBytes(name.replace('/', '.'));
                    if (bytes == null) throw new IllegalStateException("missing " + name);
                    ClassNode node = new ClassNode();
                    new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    return node;
                } catch (IOException failure) {
                    throw new IllegalStateException("cannot inspect " + name, failure);
                }
            });
        }

        void extendsClass(String owner, String parent) {
            if (!parent.equals(node(owner).superName)) throw new IllegalStateException("changed superclass: " + owner);
        }

        void method(String owner, String name, String descriptor, boolean publicAccess) {
            if (!hasMethod(owner, name, descriptor, publicAccess))
                throw new IllegalStateException("missing method: " + owner + "." + name + descriptor);
        }

        boolean hasMethod(String owner, String name, String descriptor, boolean publicAccess) {
            for (MethodNode method : node(owner).methods) if (name.equals(method.name) && descriptor.equals(method.desc)
                && (method.access & Opcodes.ACC_STATIC) == 0
                && (!publicAccess || (method.access & Opcodes.ACC_PUBLIC) != 0)) return true;
            return false;
        }

        void staticMethod(String owner, String name, String descriptor) {
            for (MethodNode method : node(owner).methods) if (name.equals(method.name) && descriptor.equals(method.desc)
                && (method.access & Opcodes.ACC_STATIC) != 0) return;
            throw new IllegalStateException("missing static method: " + owner + "." + name + descriptor);
        }

        void instanceField(String owner, String name, String descriptor) {
            for (var field : node(owner).fields) if (name.equals(field.name) && descriptor.equals(field.desc)
                && (field.access & Opcodes.ACC_STATIC) == 0) return;
            throw new IllegalStateException("missing field: " + owner + "." + name);
        }

        void pushSite(String owner, String caller) {
            callSite(owner, caller, null, Opcodes.INVOKEINTERFACE, MEDIUM, "pushPattern", PUSH);
        }

        void callSite(String owner, String caller, String callerDescriptor, int opcode, String targetOwner,
            String targetName, String targetDescriptor) {
            if (countCalls(owner, caller, callerDescriptor, opcode, targetOwner, targetName, targetDescriptor) != 1)
                throw new IllegalStateException("changed call site: " + owner + "." + caller);
        }

        int countCalls(String owner, String caller, String callerDescriptor, int opcode, String targetOwner,
            String targetName, String targetDescriptor) {
            int sites = 0;
            for (MethodNode method : node(owner).methods)
                if (caller.equals(method.name) && (callerDescriptor == null || callerDescriptor.equals(method.desc))) {
                    for (var instruction : method.instructions.toArray())
                        if (instruction instanceof MethodInsnNode call && call.getOpcode() == opcode
                            && targetOwner.equals(call.owner)
                            && targetName.equals(call.name)
                            && targetDescriptor.equals(call.desc)) sites++;
                }
            return sites;
        }

        void longConstants(String owner, String name, String descriptor, long value, int expected) {
            int count = 0;
            for (MethodNode method : node(owner).methods)
                if (name.equals(method.name) && descriptor.equals(method.desc)) {
                    for (var instruction : method.instructions.toArray())
                        if (instruction instanceof LdcInsnNode constant && Long.valueOf(value)
                            .equals(constant.cst)) count++;
                }
            if (count != expected) throw new IllegalStateException("changed batch limit: " + owner + "." + name);
        }
    }
}
