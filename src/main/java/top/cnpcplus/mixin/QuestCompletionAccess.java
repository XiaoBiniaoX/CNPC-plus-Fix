package top.cnpcplus.mixin;

import noppes.npcs.packets.server.SPacketQuestCompletionCheck;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = SPacketQuestCompletionCheck.class, remap = false)
public interface QuestCompletionAccess {
    @Invoker("handle") void cnpcplus$complete();
}
