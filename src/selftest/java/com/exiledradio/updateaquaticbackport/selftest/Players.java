package com.exiledradio.updateaquaticbackport.selftest;

import com.mojang.authlib.GameProfile;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.world.WorldServer;

import java.util.UUID;

/**
 * A real server player with a connection that goes nowhere, for tests that go through the server's own
 * right-click path (which sends packets a fake player cannot take).
 */
final class Players {

    private Players() {
    }

    static EntityPlayerMP real(WorldServer world, String name) {
        MinecraftServer server = world.getMinecraftServer();
        EntityPlayerMP player = new EntityPlayerMP(server, world,
                new GameProfile(UUID.nameUUIDFromBytes(("selftest:" + name).getBytes()), "Test" + name),
                new PlayerInteractionManager(world));
        player.connection = new NetHandlerPlayServer(server, new NetworkManager(EnumPacketDirection.SERVERBOUND), player);
        return player;
    }

    /**
     * A player logged in through {@code PlayerList} (its saved data read, the login events fired) on an open
     * connection that drops every packet, FML's too; {@code server.getPlayerList().playerLoggedOut} logs it out.
     */
    static EntityPlayerMP connect(WorldServer world, String name) {
        MinecraftServer server = world.getMinecraftServer();
        EntityPlayerMP player = new EntityPlayerMP(server, world,
                new GameProfile(UUID.nameUUIDFromBytes(("selftest:" + name).getBytes()), "Test" + name),
                new PlayerInteractionManager(world));
        NetworkManager network = new NetworkManager(EnumPacketDirection.CLIENTBOUND) {
            @Override
            public void sendPacket(net.minecraft.network.Packet<?> packet) {
            }

            @Override
            @SuppressWarnings("unchecked")
            public void sendPacket(net.minecraft.network.Packet<?> packet,
                    io.netty.util.concurrent.GenericFutureListener<? extends io.netty.util.concurrent.Future<? super Void>> listener,
                    io.netty.util.concurrent.GenericFutureListener<? extends io.netty.util.concurrent.Future<? super Void>>... more) {
            }
        };
        io.netty.channel.embedded.EmbeddedChannel channel = new io.netty.channel.embedded.EmbeddedChannel();
        net.minecraftforge.fml.relauncher.ReflectionHelper.setPrivateValue(NetworkManager.class, network, channel, "channel", "field_150746_k");
        channel.attr(net.minecraftforge.fml.common.network.handshake.NetworkDispatcher.FML_DISPATCHER).set(
                new net.minecraftforge.fml.common.network.handshake.NetworkDispatcher(network, server.getPlayerList()));
        server.getPlayerList().initializeConnectionToPlayer(network, player, new NetHandlerPlayServer(server, network, player));
        return player;
    }
}
