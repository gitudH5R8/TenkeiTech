/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.Map;
import java.util.Queue;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

import com.tenkeitech.TenkeiTech;
import com.tenkeitech.machine.AbstractGTTakeoverHub;
import com.tenkeitech.machine.MTEGTFullTakeoverHub;
import com.tenkeitech.machine.MTEGTPartialTakeoverHub;

import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.parts.IPartHost;
import appeng.api.util.DimensionalCoord;
import appeng.container.implementations.ContainerCraftingTerm;
import appeng.helpers.WirelessTerminalGuiObject;
import appeng.parts.AEBasePart;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

/** Network callbacks enqueue bounded data only; all world, AE and permission access is on server tick. */
public final class TakeoverNetwork {

    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("tenkei_gt_hub1");
    private static final Queue<Runnable> QUEUE = new ConcurrentLinkedQueue<>();
    private static final AtomicInteger SIZE = new AtomicInteger();
    private static final Map<EntityPlayer, Long> LAST_REQUEST = new WeakHashMap<>();

    private TakeoverNetwork() {}

    public static void init() {
        CHANNEL.registerMessage(Handler.class, Request.class, 0, Side.SERVER);
        CHANNEL.registerMessage(NoticeHandler.class, Notice.class, 1, Side.CLIENT);
        FMLCommonHandler.instance()
            .bus()
            .register(new Drainer());
    }

    public static void clear() {
        QUEUE.clear();
        SIZE.set(0);
        LAST_REQUEST.clear();
    }

    public static void request(int windowId, String hash) {
        TenkeiTech.proxy.markTakeoverRequest();
        CHANNEL.sendToServer(new Request(windowId, hash));
    }

    /** Only call for a player's explicit order/Start action; background failures remain chat messages. */
    public static void notice(EntityPlayer player, String reason, Object... args) {
        if (player instanceof EntityPlayerMP serverPlayer && serverPlayer.playerNetServerHandler != null)
            CHANNEL.sendTo(new Notice("tenkeitech.gui.gt_takeover." + reason, args), serverPlayer);
    }

    public static boolean supportsContainer(Container container) {
        // The client has no authoritative terminal node. Only recognize the container type here.
        return container instanceof ContainerCraftingTerm;
    }

    private static String placeOrder(EntityPlayerMP player, String hash) {
        if (!(player.openContainer instanceof ContainerCraftingTerm terminal) || !terminal.canInteractWith(player)
            || !terminal.isPowered()) return "rejected";
        IGridNode node = terminal.getNetworkNode();
        if (node == null || !node.isActive() || !validTerminal(terminal, node, player)) return "rejected";
        IGrid grid = node.getGrid();
        if (grid == null) return "rejected";
        ISecurityGrid security = grid.getCache(ISecurityGrid.class);
        if (security == null || !security.hasPermission(player, SecurityPermissions.BUILD)
            || !security.hasPermission(player, SecurityPermissions.CRAFT)) return "rejected";
        if (TakeoverRecipes.find(hash) == null) return "rejected";

        AbstractGTTakeoverHub full = null, partial = null;
        int fullCount = 0, partialCount = 0;
        int visited = 0;
        for (IGridNode candidate : hubNodes(grid)) {
            // Do not arbitrarily dispatch to the first machine, or scan an unbounded network per click.
            if (++visited > 256) return "multiple_hubs";
            if (!candidate.isActive() || candidate.getGrid() != grid
                || !(candidate.getMachine() instanceof AbstractGTTakeoverHub hub)
                || !hub.isActive()) continue;
            if (hub.isFullTakeover()) {
                full = hub;
                fullCount++;
            } else {
                partial = hub;
                partialCount++;
            }
        }
        if (fullCount > 1) return "full_network_conflict";
        AbstractGTTakeoverHub selected = fullCount == 1 ? full : partial;
        if (fullCount == 0 && partialCount > 1) return "multiple_hubs";
        if (selected == null) return "no_hub";
        TakeoverTask preview = selected.previewFromNetwork(hash, player, grid);
        return preview == null ? null : openPlan(player, selected, preview);
    }

    /** AE indexes concrete grid-machine classes. Never query only the common abstract class. */
    public static java.util.List<IGridNode> hubNodes(IGrid grid) {
        java.util.List<IGridNode> result = new java.util.ArrayList<>();
        for (IGridNode node : grid.getMachines(MTEGTFullTakeoverHub.class)) {
            result.add(node);
            if (result.size() > 256) return result;
        }
        for (IGridNode node : grid.getMachines(MTEGTPartialTakeoverHub.class)) {
            result.add(node);
            if (result.size() > 256) return result;
        }
        return result;
    }

    public static int onlineFullCount(IGrid grid) {
        int count = 0, visited = 0;
        for (IGridNode node : grid.getMachines(MTEGTFullTakeoverHub.class)) {
            if (++visited > 256) return 2;
            if (node.isActive() && node.getGrid() == grid
                && node.getMachine() instanceof MTEGTFullTakeoverHub hub
                && hub.isActive()) count++;
        }
        return count;
    }

    public static boolean reservationConflict(IGrid grid, AbstractGTTakeoverHub owner, TakeoverOrder request) {
        java.util.Set<OutputKey> wanted = new java.util.HashSet<>();
        for (net.minecraft.nbt.NBTTagCompound key : request.patterns.values()) {
            gregtech.api.util.GTRecipe recipe = TakeoverRecipes.find(key);
            if (recipe == null) return true;
            wanted.add(new OutputKey(recipe.mOutputs[0]));
        }
        int visited = 0;
        for (IGridNode node : hubNodes(grid)) {
            if (++visited > 256) return true;
            if (!node.isActive() || !(node.getMachine() instanceof AbstractGTTakeoverHub hub)) continue;
            for (TakeoverOrder task : hub.orders()) {
                if (hub == owner && task == request) continue;
                for (TakeoverPattern pattern : hub.reservationPatterns(task)) {
                    if (wanted.contains(
                        new OutputKey(
                            ((appeng.api.storage.data.IAEItemStack) pattern.getCondensedAEOutputs()[0])
                                .getItemStack())))
                        return true;
                }
            }
        }
        return false;
    }

    private static String openPlan(EntityPlayerMP player, AbstractGTTakeoverHub hub, TakeoverTask task) {
        if (task == null) return "rejected";
        boolean opened = false;
        try {
            opened = TakeoverPlanGui.open(player, hub, task);
            return opened ? null : "rejected";
        } finally {
            if (!opened) hub.closePreview(task);
        }
    }

    static boolean validTerminal(ContainerCraftingTerm terminal, IGridNode node, EntityPlayerMP player) {
        if (node == null || !node.isActive() || node.getGrid() == null) return false;
        Object target = terminal.getTarget();
        if (!(target instanceof IActionHost host)) return false;
        IGridNode current = host.getActionableNode();
        if (current == null || !current.isActive() || current.getGrid() != node.getGrid()) return false;
        if (target instanceof WirelessTerminalGuiObject wireless) return wireless.rangeCheck();

        // Check the terminal's distance and identity, not the remote hub's distance. Never load a chunk.
        if (node.getMachine() != target) return false;
        DimensionalCoord pos = node.getGridBlock()
            .getLocation();
        if (pos == null || pos.getWorld() != player.worldObj
            || !player.worldObj.blockExists(pos.x, pos.y, pos.z)
            || player.getDistanceSq(pos.x + .5, pos.y + .5, pos.z + .5) > 64) return false;
        TileEntity tile = player.worldObj.getTileEntity(pos.x, pos.y, pos.z);
        if (tile == null || tile.isInvalid()) return false;
        if (target instanceof TileEntity) return tile == target;
        if (target instanceof AEBasePart part) {
            IPartHost parts = part.getHost();
            if (parts == null || parts.getTile() != tile) return false;
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                if (parts.getPart(side) == target) return true;
            }
        }
        return false;
    }

    public static final class Request implements IMessage {

        int window;
        String hash;

        public Request() {}

        Request(int window, String hash) {
            this.window = window;
            this.hash = hash;
        }

        public void fromBytes(ByteBuf buffer) {
            window = buffer.readInt();
            if (buffer.readableBytes() != 64) throw new IllegalArgumentException("Invalid recipe fingerprint");
            byte[] bytes = new byte[64];
            buffer.readBytes(bytes);
            hash = new String(bytes, java.nio.charset.StandardCharsets.US_ASCII);
            if (!hash.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid recipe fingerprint");
        }

        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(window);
            buffer.writeBytes(hash.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        }
    }

    public static final class Handler implements IMessageHandler<Request, IMessage> {

        public IMessage onMessage(Request request, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().playerEntity;
            if (SIZE.incrementAndGet() > 128) {
                SIZE.decrementAndGet();
                return new Notice("tenkeitech.gui.gt_takeover.request_busy");
            }
            long received = System.nanoTime();
            QUEUE.offer(() -> {
                if (player.isDead || player.playerNetServerHandler == null) return;
                if (player.openContainer == null || player.openContainer.windowId != request.window) {
                    notice(player, "rejected");
                    return;
                }
                long tick = player.worldObj.getTotalWorldTime();
                if (LAST_REQUEST.getOrDefault(player, Long.MIN_VALUE) == tick) {
                    notice(player, "request_busy");
                    return;
                }
                LAST_REQUEST.put(player, tick);
                long started = System.nanoTime();
                TenkeiTech.LOG.info(
                    "[GTTakeoverPlan] request recipe={} window={} queueMs={} event=dispatch-begin",
                    request.hash,
                    request.window,
                    TakeoverPlanTrace.millis(started - received));
                String status;
                try {
                    status = placeOrder(player, request.hash);
                } catch (RuntimeException e) {
                    TenkeiTech.LOG.error("[GTTakeover] Order request failed", e);
                    status = "resources";
                } finally {
                    TenkeiTech.LOG.info(
                        "[GTTakeoverPlan] request recipe={} window={} dispatchMs={} event=dispatch-end",
                        request.hash,
                        request.window,
                        TakeoverPlanTrace.millis(System.nanoTime() - started));
                }
                if (status != null) notice(player, status);
            });
            return null;
        }
    }

    /** Unreleased hub1 protocol: C2S 0 = Request; S2C 1 = Notice. No client classes here. */
    public static final class Notice implements IMessage {

        public String key;
        public String[] args;

        public Notice() {}

        public Notice(String key, Object... arguments) {
            this.key = bounded(key, 128);
            int count = arguments == null ? 0 : Math.min(8, arguments.length);
            this.args = new String[count];
            for (int i = 0; i < count; i++) args[i] = bounded(arguments[i], 256);
        }

        private static String bounded(Object value, int limit) {
            String text = value == null ? "" : String.valueOf(value);
            return text.length() > limit ? text.substring(0, limit) : text;
        }

        private static String read(ByteBuf buffer, int limit) {
            int bytes = buffer.readUnsignedShort();
            if (bytes > limit * 4 || bytes > buffer.readableBytes())
                throw new IllegalArgumentException("Oversized takeover notice");
            byte[] data = new byte[bytes];
            buffer.readBytes(data);
            String text = new String(data, java.nio.charset.StandardCharsets.UTF_8);
            if (text.length() > limit) throw new IllegalArgumentException("Oversized takeover notice text");
            return text;
        }

        private static void write(ByteBuf buffer, String text) {
            byte[] data = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            buffer.writeShort(data.length);
            buffer.writeBytes(data);
        }

        public void fromBytes(ByteBuf buffer) {
            key = read(buffer, 128);
            if (!key.matches("tenkeitech\\.gui\\.gt_takeover\\.[a-z_]+"))
                throw new IllegalArgumentException("Invalid takeover notice key");
            int count = buffer.readUnsignedByte();
            if (count > 8) throw new IllegalArgumentException("Oversized takeover notice arguments");
            args = new String[count];
            for (int i = 0; i < count; i++) args[i] = read(buffer, 256);
            if (buffer.isReadable()) throw new IllegalArgumentException("Trailing takeover notice data");
        }

        public void toBytes(ByteBuf buffer) {
            write(buffer, key);
            buffer.writeByte(args.length);
            for (String arg : args) write(buffer, arg);
        }
    }

    public static final class NoticeHandler implements IMessageHandler<Notice, IMessage> {

        public IMessage onMessage(Notice notice, MessageContext context) {
            TenkeiTech.proxy.enqueueTakeoverNotice(notice, context.getClientHandler());
            return null;
        }
    }

    public static final class Drainer {

        @SubscribeEvent(priority = EventPriority.HIGH)
        public void tick(TickEvent.ServerTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            for (int i = 0; i < 32; i++) {
                Runnable task = QUEUE.poll();
                if (task == null) break;
                SIZE.decrementAndGet();
                try {
                    task.run();
                } catch (RuntimeException e) {
                    com.tenkeitech.TenkeiTech.LOG.error("[GTTakeover] Request failed", e);
                }
            }
        }
    }
}
