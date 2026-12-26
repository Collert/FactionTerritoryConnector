package com.ftc.network;

import com.ftc.City;
import com.ftc.ClaimService;
import com.ftc.FactionTerritoryConnector;
import com.ftc.Raids;
import com.ftc.client.ClientTerritories;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class Network {
    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(FactionTerritoryConnector.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Server to client: a city is new or changed. */
    public record UpdateCity(City city) {}

    /** Server to client: a city is gone. */
    public record RemoveCity(City.Key key) {}

    /** Client to server: claim (or give up) this rectangle of overworld chunks. The server checks everything. */
    public record ClaimRequest(boolean claim, int left, int top, int right, int bottom) {}

    /** Client to server: start a raid on this city. The server checks everything. */
    public record RaidRequest(City.Key city) {}

    private Network() {}

    public static void register() {
        CHANNEL.registerMessage(0, UpdateCity.class, (m, buf) -> m.city().write(buf), buf -> new UpdateCity(City.read(buf)),
                (m, ctx) -> onClient(ctx, () -> ClientTerritories.updateCity(m.city())), Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1, RemoveCity.class, (m, buf) -> m.key().write(buf), buf -> new RemoveCity(City.Key.read(buf)),
                (m, ctx) -> onClient(ctx, () -> ClientTerritories.removeCity(m.key())), Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, ClaimRequest.class, Network::writeRequest,
                buf -> new ClaimRequest(buf.readBoolean(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt()),
                Network::handleRequest, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(3, RaidRequest.class, (m, buf) -> m.city().write(buf), buf -> new RaidRequest(City.Key.read(buf)),
                Network::handleRaid, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    private static void writeRequest(ClaimRequest m, FriendlyByteBuf buf) {
        buf.writeBoolean(m.claim());
        buf.writeInt(m.left());
        buf.writeInt(m.top());
        buf.writeInt(m.right());
        buf.writeInt(m.bottom());
    }

    private static void handleRequest(ClaimRequest m, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null) ClaimService.handle(player, m.claim(), m.left(), m.top(), m.right(), m.bottom());
        });
        context.get().setPacketHandled(true);
    }

    private static void handleRaid(RaidRequest m, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null) Raids.request(player, m.city());
        });
        context.get().setPacketHandled(true);
    }

    private static void onClient(Supplier<NetworkEvent.Context> context, Runnable action) {
        context.get().enqueueWork(action);
        context.get().setPacketHandled(true);
    }

    public static void sendToAll(Object message) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), message);
    }

    public static void sendTo(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }
}
