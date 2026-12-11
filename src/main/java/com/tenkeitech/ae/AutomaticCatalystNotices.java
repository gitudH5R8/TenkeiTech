/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.ae;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;

import com.tenkeitech.integration.quantum.QuantumCpu;

import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.PlayerSource;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.util.item.AEItemStack;
import gregtech.GTLoggers;

public final class AutomaticCatalystNotices {

    private final Map<IAEItemStack, String> states = new HashMap<>();
    private String orderId;

    public boolean report(CraftingCPUCluster cpu, BaseActionSource source, ItemStack catalyst, String state) {
        try {
            ICraftingLink order = cpu.getLastCraftingLink();
            if (order == null || catalyst == null) return false;
            String id = order.getCraftingID();
            if (!id.equals(orderId)) {
                states.clear();
                orderId = id;
            }
            IAEItemStack key = AEItemStack.create(catalyst);
            String previous = states.get(key);
            boolean installed = "installed".equals(state);
            if (installed) {
                if (previous == null) return false;
                states.remove(key);
            } else if (state.equals(previous) || ("started".equals(state) && previous != null)) {
                return false;
            }
            String playerName = source instanceof PlayerSource player ? player.player.getCommandSenderName()
                : cpu.getSourcePlayer();
            EntityPlayerMP recipient = null;
            if (playerName != null && !playerName.isEmpty()) {
                MinecraftServer server = MinecraftServer.getServer();
                recipient = server == null ? null
                    : server.getConfigurationManager()
                        .func_152612_a(playerName);
                if (recipient == null) return false;
            } else if (!(cpu instanceof QuantumCpu)) {
                return false;
            }
            if (!installed) states.put(key, state);
            String name = catalyst.getDisplayName();
            if (cpu instanceof QuantumCpu)
                GTLoggers.GT_FML_LOGGER.info("[QuantumCatalyst] state={} catalyst={} parent={}", state, name, orderId);
            if (recipient != null) recipient
                .addChatMessage(new ChatComponentTranslation("tenkeitech.chat.automatic_catalyst." + state, name));
        } catch (RuntimeException failure) {
            GTLoggers.GT_FML_LOGGER
                .warn("Could not report automatic catalyst status {} for {}", state, orderId, failure);
        }
        return true;
    }

    public void delivered(IAEStack<?> catalyst) {
        if (!states.isEmpty()) states.remove(catalyst);
    }

    public void clear() {
        states.clear();
        orderId = null;
    }
}
