package top.cnpcplus.mixin;

import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import top.cnpcplus.client.gui.QuestObjectiveScrollAccess;

@Mixin(value = AbstractContainerEventHandler.class, remap = false)
public abstract class MixinAbstractContainerEventHandlerQuestScroll implements ContainerEventHandler {
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if ((Object)this instanceof QuestObjectiveScrollAccess access) {
            var list = access.cnpcplus$getObjectiveList();
            if (list != null && list.mouseScrolled(mouseX, mouseY, horizontal, vertical)) return true;
        }
        return ContainerEventHandler.super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }
}
