package bin.cnpcplus.trader.network;

import bin.cnpcplus.CnpcPlus;
import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.TraderGrid;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PacketTraderPageSync(int containerId, CompoundTag data) implements CustomPacketPayload {
    public static final Type<PacketTraderPageSync> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CnpcPlus.MODID, "trader_page_sync_v2"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PacketTraderPageSync> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, PacketTraderPageSync::containerId,
                    ByteBufCodecs.COMPOUND_TAG, PacketTraderPageSync::data, PacketTraderPageSync::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PacketTraderPageSync msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> bin.cnpcplus.trader.client.TraderPageSyncClient.apply(ctx.player(), msg));
    }

    public static void send(ServerPlayer player, AbstractContainerMenu menu) {
        var role = TraderGrid.role(menu);
        if (role != null) PacketDistributor.sendToPlayer(player,
                new PacketTraderPageSync(menu.containerId, role.writeNBT(new CompoundTag())));
    }
}
