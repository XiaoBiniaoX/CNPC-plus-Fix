package top.cnpcplus.trader.network;

import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import top.cnpcplus.trader.TraderGrid;
import top.cnpcplus.trader.client.TraderGridClient;

public record PacketTraderState(int containerId, CompoundTag data) {
    public void encode(FriendlyByteBuf buf) { buf.writeInt(containerId); buf.writeNbt(data); }
    public static PacketTraderState decode(FriendlyByteBuf buf) { return new PacketTraderState(buf.readInt(), buf.readNbt()); }
    public static void handle(PacketTraderState msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> TraderGridClient.receive(msg));
        ctx.get().setPacketHandled(true);
    }
    public static void send(ServerPlayer player, AbstractContainerMenu menu) {
        var role = TraderGrid.role(menu);
        if (role != null) TraderPagePacketHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new PacketTraderState(menu.containerId, role.writeNBT(new CompoundTag())));
    }
}
