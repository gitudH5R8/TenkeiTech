/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.client;

import java.util.concurrent.ArrayBlockingQueue;

import net.minecraft.client.Minecraft;
import net.minecraft.network.INetHandler;
import net.minecraft.util.StatCollector;

import com.tenkeitech.gui.GuiTakeoverNotice;
import com.tenkeitech.takeover.TakeoverNetwork.Notice;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Network threads only offer bounded notices; GUI and translation work belongs to client tick. */
@SideOnly(Side.CLIENT)
public final class TakeoverNoticeClient {

    private static final ArrayBlockingQueue<Received> NOTICES = new ArrayBlockingQueue<>(16);
    private static final long MAX_AGE = java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
    private static INetHandler requestedConnection;
    private static long requestedAt;

    public static void enqueue(Notice notice, INetHandler connection) {
        NOTICES.offer(new Received(notice, connection));
    }

    public static void markRequest() {
        requestedConnection = Minecraft.getMinecraft()
            .getNetHandler();
        requestedAt = System.nanoTime();
    }

    public static void show(String key) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null
            || mc.getNetHandler() == null
            || !mc.getNetHandler()
                .getNetworkManager()
                .isChannelOpen())
            return;
        if (mc.currentScreen == null
            && (requestedConnection != mc.getNetHandler() || System.nanoTime() - requestedAt > MAX_AGE)) return;
        GuiTakeoverNotice.show(StatCollector.translateToLocal(key));
    }

    @SubscribeEvent
    public void disconnected(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        NOTICES.clear();
        // Connection identity makes any previous request ineligible after reconnecting.
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        INetHandler current = mc.getNetHandler();
        if (current == null || mc.thePlayer == null
            || mc.theWorld == null
            || !mc.getNetHandler()
                .getNetworkManager()
                .isChannelOpen()) {
            NOTICES.clear();
            requestedConnection = null;
            return;
        }
        Received received;
        for (int i = 0; i < 16 && (received = NOTICES.poll()) != null; i++) {
            if (received.connection != current || System.nanoTime() - received.at > MAX_AGE) continue;
            if (mc.currentScreen == null
                && (requestedConnection != current || System.nanoTime() - requestedAt > MAX_AGE)) continue;
            GuiTakeoverNotice
                .show(StatCollector.translateToLocalFormatted(received.notice.key, (Object[]) received.notice.args));
        }
    }

    private static final class Received {

        final Notice notice;
        final INetHandler connection;
        final long at = System.nanoTime();

        Received(Notice notice, INetHandler connection) {
            this.notice = notice;
            this.connection = connection;
        }
    }
}
