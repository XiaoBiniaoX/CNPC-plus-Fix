package top.cnpcplus.wand.client;

import net.minecraft.client.Minecraft;
import top.cnpcplus.wand.network.WandNpcPacket;

public final class WandPreviewReceiver {
    private WandPreviewReceiver() {}
    public static void freezeState(boolean global, boolean allowed, int[] ids) {
        if (Minecraft.getInstance().screen instanceof GuiWandNpcList screen) screen.acceptFreezeState(global, allowed, ids);
    }
    public static void accept(WandNpcPacket.Snapshot packet) {
        if (Minecraft.getInstance().screen instanceof GuiWandNpcList screen) {
            if (packet.copying()) screen.acceptCopy(packet.request(), packet.data());
            else screen.acceptPreview(packet.entityId(), packet.request(), packet.data());
        } else if (packet.copying() && Minecraft.getInstance().screen instanceof noppes.npcs.client.gui.GuiNpcMobSpawnerAdd screen) {
            var reply = new net.minecraft.nbt.CompoundTag();
            reply.putLong("CNPCPlusCopyRequest", packet.request());
            if (packet.data() != null) reply.put("CNPCPlusClone", packet.data());
            screen.setGuiData(reply);
        }
    }
}
