package top.cnpcplus.mixin;

import noppes.npcs.client.gui.custom.components.CustomGuiButtonList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = CustomGuiButtonList.class, remap = false)
public interface CustomButtonDirectionAccess {
    @Accessor("isRight") boolean cnpcplus$isRight();
    @Accessor("isRight") void cnpcplus$setRight(boolean right);
}
