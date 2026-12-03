/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import org.lwjgl.input.Keyboard;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** A local modal screen. The server's terminal/confirmation container stays open throughout. */
@SideOnly(Side.CLIENT)
public final class GuiTakeoverNotice extends GuiScreen {

    private final GuiScreen parent;
    private final Container parentContainer;
    private final EntityPlayer owner;
    private String message;
    private List<String> lines = new ArrayList<>();
    private int left, top, panelWidth, panelHeight;

    private GuiTakeoverNotice(GuiScreen parent, Container parentContainer, String message) {
        this.parent = parent;
        this.parentContainer = parentContainer;
        this.owner = Minecraft.getMinecraft().thePlayer;
        this.message = message;
    }

    /** Called only on the client main thread, including the local NEI rejection path. */
    public static void show(String message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;
        if (mc.currentScreen instanceof GuiTakeoverNotice notice) {
            notice.message = message;
            notice.initGui();
            return;
        }
        GuiScreen parent = mc.currentScreen;
        Container container = mc.thePlayer.openContainer;
        switchScreen(mc, new GuiTakeoverNotice(parent, container, message));
    }

    private static void switchScreen(Minecraft mc, GuiScreen screen) {
        EntityPlayer player = mc.thePlayer;
        ItemStack held = player == null ? null : player.inventory.getItemStack();
        try {
            mc.displayGuiScreen(screen);
        } finally {
            // 1.7.10 GuiContainer.onGuiClosed clears the local cursor, without closing the server container.
            if (player != null) player.inventory.setItemStack(held);
        }
    }

    @Override
    public void initGui() {
        panelWidth = Math.max(1, Math.min(width - 24, 360));
        int textWidth = Math.max(1, panelWidth - 32);
        String text = message == null ? "" : message;
        if (text.length() > 4096) text = text.substring(0, 4096) + "...";
        lines = new ArrayList<>(fontRendererObj.listFormattedStringToWidth(text, textWidth));
        int maxHeight = Math.max(76, Math.min(height - 24, 240));
        int maxLines = Math.max(1, (maxHeight - 76) / fontRendererObj.FONT_HEIGHT);
        if (lines.size() > maxLines) {
            lines = new ArrayList<>(lines.subList(0, maxLines));
            lines.set(
                maxLines - 1,
                fontRendererObj.trimStringToWidth(lines.get(maxLines - 1), Math.max(1, textWidth - 12)) + "...");
        }
        panelHeight = Math
            .min(Math.max(112, 76 + lines.size() * fontRendererObj.FONT_HEIGHT), Math.max(1, height - 16));
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        buttonList.clear();
        buttonList.add(
            new GuiButton(
                0,
                (width - 100) / 2,
                top + panelHeight - 30,
                100,
                20,
                StatCollector.translateToLocal("tenkeitech.gui.gt_takeover.notice_ok")));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawRect(0, 0, width, height, 0xb8000000);
        drawRect(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, 0xff963e45);
        drawRect(left, top, left + panelWidth, top + panelHeight, 0xff202329);
        drawRect(left, top, left + panelWidth, top + 26, 0xff902f38);
        drawCenteredString(
            fontRendererObj,
            StatCollector.translateToLocal("tenkeitech.gui.gt_takeover.notice_title"),
            width / 2,
            top + 9,
            0xffffff);
        int y = top + 39;
        for (String line : lines) {
            fontRendererObj.drawString(line, left + 16, y, 0xeeeeee);
            y += fontRendererObj.FONT_HEIGHT;
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void close() {
        boolean valid = parent != null && mc.thePlayer == owner
            && mc.thePlayer != null
            && mc.thePlayer.openContainer == parentContainer;
        if (parent instanceof GuiContainer container)
            valid &= mc.thePlayer != null && mc.thePlayer.openContainer == container.inventorySlots;
        switchScreen(mc, valid ? parent : null);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) close();
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_RETURN
            || key == Keyboard.KEY_NUMPADENTER
            || key == Keyboard.KEY_SPACE) close();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
