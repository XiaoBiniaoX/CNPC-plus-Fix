package top.cnpcplus.mixin;

import noppes.npcs.client.gui.roles.GuiNpcTransporter;
import noppes.npcs.controllers.data.TransportLocation;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import noppes.npcs.shared.client.gui.components.GuiTextFieldNop;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.transport.client.GuiTransporterVisualEditor;
import top.cnpcplus.transport.TransportVisualMeta;

/**
 * 任务241：传送师（GuiNpcTransporter）职业页加「可视化编辑」入口按钮（id 50）。
 * 可视化编辑器直接修改原生 location，退出时返回职业页。
 */
@Mixin(value = GuiNpcTransporter.class, remap = false)
public abstract class MixinGuiNpcTransporterEditorButton {

    @Shadow(remap = false)
    public TransportLocation location;
    @Unique private String cnpcplus$pendingName = "";
    @Unique private int cnpcplus$pendingId = -1;

    @Inject(method = "m_7856_", at = @At("TAIL"), remap = false)
    private void cnpcplus$addEditorButton(CallbackInfo ci) {
        GuiNpcTransporter self = (GuiNpcTransporter) (Object) this;
        GuiButtonNop edit = new GuiButtonNop(self, 50,
                self.guiLeft + 4, self.guiTop + 56, 90, 20,
                net.minecraft.client.resources.language.I18n.get("cnpcplus.transporter.edit"));
        edit.active = this.location != null && this.location.id >= 0;
        self.addButton(edit);
        GuiTextFieldNop name = self.getTextField(0);
        if (name != null) {
            name.setMaxLength(64);
            name.setResponder(s -> {
                if (this.location == null || this.location.id < 0 || s == null || s.trim().isEmpty()) return;
                this.cnpcplus$pendingName = s.trim();
                this.cnpcplus$pendingId = this.location.id;
                this.location.name = this.cnpcplus$pendingName;
            });
        }
        if (self.getSubGui() instanceof GuiTransporterVisualEditor editor) editor.syncParentLocation();
    }

    @Inject(method = "buttonEvent", at = @At("HEAD"), cancellable = true, remap = false)
    private void cnpcplus$openEditor(GuiButtonNop button, CallbackInfo ci) {
        if (button.id != 50) return;
        ci.cancel();
        GuiNpcTransporter self = (GuiNpcTransporter) (Object) this;
        if (this.location == null || this.location.id < 0) return;
        GuiTextFieldNop name = self.getTextField(0);
        if (name != null && !name.getValue().trim().isEmpty()) this.location.name = name.getValue().trim();
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        minecraft.setScreen(new GuiTransporterVisualEditor(minecraft.screen, this.location, self.npc.getId()));
    }

    @Redirect(method = "save", at = @At(value = "FIELD",
            target = "Lnoppes/npcs/controllers/data/TransportLocation;pos:Lnet/minecraft/core/BlockPos;",
            opcode = Opcodes.PUTFIELD), require = 1)
    private void cnpcplus$useEditorOrManualPos(TransportLocation target, BlockPos editorPos) {
        if (!((TransportVisualMeta) (Object) target).cnpcplus$hasManualPos()) target.pos = editorPos;
    }

    @Redirect(method = "save", at = @At(value = "FIELD",
            target = "Lnoppes/npcs/controllers/data/TransportLocation;dimension:Lnet/minecraft/resources/ResourceKey;",
            opcode = Opcodes.PUTFIELD), require = 1)
    private void cnpcplus$useEditorOrManualDimension(TransportLocation target, ResourceKey<Level> editorDimension) {
        if (!((TransportVisualMeta) (Object) target).cnpcplus$hasManualPos()) target.dimension = editorDimension;
    }

    @Inject(method = "setGuiData", at = @At("TAIL"), remap = false)
    private void cnpcplus$restorePendingName(CompoundTag data, CallbackInfo ci) {
        GuiNpcTransporter self = (GuiNpcTransporter) (Object) this;
        if (this.location != null && this.location.id == this.cnpcplus$pendingId
                && !this.cnpcplus$pendingName.isEmpty()) {
            this.location.name = this.cnpcplus$pendingName;
            GuiTextFieldNop name = self.getTextField(0);
            if (name != null) name.setValue(this.cnpcplus$pendingName);
        }
        if (self.getSubGui() instanceof GuiTransporterVisualEditor editor) editor.syncParentLocation();
    }
}
