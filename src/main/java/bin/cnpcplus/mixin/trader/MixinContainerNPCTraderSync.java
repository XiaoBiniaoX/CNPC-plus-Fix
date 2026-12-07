package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.craftingview.network.CraftingViewNetwork;
import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.network.PacketTraderPageSync;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.roles.RoleTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Build both sides alike; send the grid after the window id is assigned. */
@Mixin(value = {ContainerNPCTrader.class, ContainerNPCTraderSetup.class}, remap = false)
public abstract class MixinContainerNPCTraderSync extends Container {

    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void cnpcplus$syncPage(EntityNPCInterface npc, EntityPlayer player, CallbackInfo ci) {
        RoleTrader role = (RoleTrader) npc.roleInterface;
        TraderPager.switchPage(role, 0);
        TraderGrid.layout(this, player.inventory);
    }

    @Override public void addListener(IContainerListener listener) {
        if (listener instanceof EntityPlayerMP) {
            CraftingViewNetwork.CHANNEL.sendTo(new PacketTraderPageSync(this), (EntityPlayerMP) listener);
        }
        super.addListener(listener);
    }
}
