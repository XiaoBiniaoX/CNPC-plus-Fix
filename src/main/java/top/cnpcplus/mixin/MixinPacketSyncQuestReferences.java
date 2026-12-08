package top.cnpcplus.mixin;

import noppes.npcs.packets.client.PacketSync;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.quest.QuestSyncFix;

@Mixin(value = PacketSync.class, remap = false)
public abstract class MixinPacketSyncQuestReferences {
    @Shadow @Final private int type;
    @Shadow @Final private boolean syncEnd;

    @Inject(method = "handle", at = @At("TAIL"), remap = false, require = 1)
    private void cnpcplus$refreshActiveDefinitions(CallbackInfo ci) {
        if (type == 3 && syncEnd) QuestSyncFix.refreshActiveQuestDefinitions();
    }
}
