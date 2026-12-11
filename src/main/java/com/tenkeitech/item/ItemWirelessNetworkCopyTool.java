/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.item;

import java.util.List;
import java.util.UUID;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.tenkeitech.Config;
import com.tenkeitech.machine.MTEWirelessNetworkCore;
import com.tenkeitech.wireless.WirelessAeEventHandler;
import com.tenkeitech.wireless.WirelessAeRuntimeRegistry;
import com.tenkeitech.wireless.WirelessAeTargetLocation;
import com.tenkeitech.wireless.WirelessAeTargetResolver;
import com.tenkeitech.wireless.WirelessAeWorldData;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.ItemList;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;

/** Stores one wireless network identity, using the data stick's left-copy/right-paste convention. */
public final class ItemWirelessNetworkCopyTool extends Item {

    private static final String DATA = "tenkeitechWirelessNetwork";
    private static final String MOST = "frequencyMost";
    private static final String LEAST = "frequencyLeast";

    public ItemWirelessNetworkCopyTool() {
        setUnlocalizedName("tenkeitech.wireless_network_copy_tool");
        setTextureName("minecraft:paper");
        setCreativeTab(CreativeTabs.tabTools);
        setMaxStackSize(1);
    }

    public void use(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, boolean copy) {
        if (!(player instanceof EntityPlayerMP) || !(world instanceof WorldServer server)) return;
        if (!Config.enableWirelessAe) {
            send(player, "core_offline");
            return;
        }
        if (!player.canPlayerEdit(x, y, z, side, stack) || MinecraftServer.getServer()
            .isBlockProtected(server, x, y, z, player)
            || !(world.getTileEntity(x, y, z) instanceof IGregTechTileEntity tile)
            || !tile.canAccessData()
            || tile.getMetaTileEntity() == null
            || (tile instanceof BaseMetaTileEntity base && base.privateAccess()
                && !player.getUniqueID()
                    .equals(base.getOwnerUuid()))
            || !tile.getMetaTileEntity()
                .isAccessAllowed(player)) {
            send(player, "access_denied");
            return;
        }
        if (!WirelessAeTargetResolver.isLoadedGtMeHatch(world, x, y, z)) {
            send(player, "invalid_target");
            return;
        }
        WirelessAeWorldData data = WirelessAeWorldData.get(world);
        if (copy) {
            WirelessAeWorldData.MembershipRecord member = data
                .getMembershipAtBlock(world.provider.dimensionId, x, y, z);
            if (member == null) {
                send(player, "copy_tool.source_unbound");
                return;
            }
            WirelessAeWorldData.NetworkRecord network = data
                .getAccessibleNetwork(player.getUniqueID(), member.frequency());
            if (network == null) {
                send(player, "access_denied");
                return;
            }
            NBTTagCompound saved = new NBTTagCompound();
            saved.setLong(
                MOST,
                member.frequency()
                    .getMostSignificantBits());
            saved.setLong(
                LEAST,
                member.frequency()
                    .getLeastSignificantBits());
            saved.setString("name", network.name());
            if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
            stack.getTagCompound()
                .setTag(DATA, saved);
            player.inventory.markDirty();
            ((EntityPlayerMP) player).sendContainerToPlayer(player.inventoryContainer);
            player.addChatMessage(new ChatComponentTranslation("tenkeitech.wireless.copy_tool.copied", network.name()));
            return;
        }
        NBTTagCompound saved = savedNetwork(stack);
        if (saved == null) {
            send(player, "copy_tool.empty");
            return;
        }
        UUID frequency = new UUID(saved.getLong(MOST), saved.getLong(LEAST));
        if (data.getNetwork(frequency) == null) {
            send(player, "copy_tool.network_missing");
            return;
        }
        WirelessAeWorldData.NetworkRecord network = data.getAccessibleNetwork(player.getUniqueID(), frequency);
        if (network == null) {
            send(player, "access_denied");
            return;
        }
        MTEWirelessNetworkCore core = WirelessAeRuntimeRegistry.findLoadedCore(world, network);
        if (core == null) {
            send(player, "core_offline");
            return;
        }
        WirelessAeTargetLocation target = WirelessAeTargetResolver.resolveLoadedGtMeHatch(world, x, y, z);
        WirelessAeEventHandler.send(player, WirelessAeEventHandler.getTranslationKey(core.pasteTarget(player, target)));
    }

    private static void send(EntityPlayer player, String key) {
        WirelessAeEventHandler.send(player, "tenkeitech.wireless." + key);
    }

    private static NBTTagCompound savedNetwork(ItemStack stack) {
        if (!stack.hasTagCompound() || !stack.getTagCompound()
            .hasKey(DATA, 10)) return null;
        NBTTagCompound saved = stack.getTagCompound()
            .getCompoundTag(DATA);
        return saved.hasKey(MOST, 4) && saved.hasKey(LEAST, 4) ? saved : null;
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, int x, int y, int z, EntityPlayer player) {
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamage(int damage) {
        return ItemList.Tool_DataStick.get(1)
            .getIconIndex();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> tooltip, boolean advanced) {
        tooltip.add(StatCollector.translateToLocal("tenkeitech.wireless.copy_tool.usage"));
        NBTTagCompound saved = savedNetwork(stack);
        if (saved != null) tooltip.add(
            StatCollector.translateToLocalFormatted("tenkeitech.wireless.copy_tool.stored", saved.getString("name")));
    }
}
