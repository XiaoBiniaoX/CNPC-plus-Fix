package top.cnpcplus.mixin;

import noppes.npcs.client.gui.GuiNpcMobSpawnerAdd;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import noppes.npcs.shared.client.gui.components.GuiLabel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.clone.CloneMounts;
import top.cnpcplus.wand.network.WandNpcPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 修复复制魔杖保存界面「同名覆盖提示查错了分页」。
 *
 * <p>根因（原版源码 + 字节码双实证）：buttonEvent 里有一个局部变量遮蔽了静态字段
 * <pre>int tab = guibutton.getValue() + 1;   // 字节码 offset 26-32，istore 4</pre>
 * 而这里的 {@code guibutton} 是**保存按钮**（id 0），它由不带 display 数组的构造函数创建，
 * {@code GuiButtonNop.getValue()} 返回的 displayValue 恒为 0 —— 于是这个局部 tab 恒等于 1。
 *
 * <p>真正记录用户所选分页的是静态字段 tab（offset 118-124，只在按钮 id==2 时 putstatic），
 * 而 {@code accept()} 落盘时用的正是这个静态字段。结果：
 * <ul>
 *   <li>存在性检查永远问「Tab 1 里有没有这个名字」</li>
 *   <li>实际写入却落在用户选择的分页</li>
 * </ul>
 * 用户选了 Tab 3 覆盖同名克隆时，Tab 1 没有该名字 → 不弹确认框、直接静默保存；
 * 反之 Tab 1 恰好有同名时，又会对一个其实空闲的名字弹出多余的覆盖确认。
 * 加上 tab 是 static、跨界面开启持续存在，行为看起来是随机的。
 *
 * <p>修法：把那个局部变量改写成静态字段的真实值，让检查与写入用同一个分页。
 * 只改一个局部变量，不动按钮布局、不动包结构、不动落盘逻辑。
 *
 * <p>index=4 是该局部变量在 LVT 中的槽位（this=0, guibutton=1, id=2, name=3, tab=4），
 * 已由 javap 字节码 {@code istore 4} 确认；用槽位而非变量名，不依赖调试信息是否保留。
 */
@Mixin(value = GuiNpcMobSpawnerAdd.class, remap = false)
public abstract class MixinGuiNpcMobSpawnerAddTab extends GuiNPCInterface {

    @Shadow private CompoundTag compound;
    @Shadow private static boolean serverSide;
    @Unique private long cnpcplus$request;
    @Unique private boolean cnpcplus$copyFailed;

    @Inject(method = "m_7856_", at = @At("TAIL"), require = 1)
    private void cnpcplus$riders(CallbackInfo ci) {
        var source = compound.getCompound(CloneMounts.SOURCE);
        addLabel(new GuiLabel(90, "cnpcplus.clone.copyRiders", guiLeft + 4, guiTop + 124));
        addButton(new GuiButtonNop(this, 90, guiLeft + 100, guiTop + 119, 66, 20,
                new String[]{"gui.no", "gui.yes"}, source.getBoolean("Riders") ? 1 : 0));
        getButton(90).setEnabled(source.hasUUID("UUID") && cnpcplus$request == 0);
        getButton(0).setEnabled(cnpcplus$request == 0 && !cnpcplus$copyFailed);
        addButton(new GuiButtonNop(this, 91, guiLeft + 4, guiTop + 169, 162, 20, "cnpcplus.clone.copyAndEdit"));
        getButton(91).setEnabled(cnpcplus$request == 0 && !cnpcplus$copyFailed
                && !top.cnpcplus.clone.client.CloneEditorClient.isPending(this));
    }

    @Inject(method = "buttonEvent", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$toggleRiders(GuiButtonNop button, CallbackInfo ci) {
        if (button.id == 91) {
            ci.cancel();
            if (cnpcplus$request != 0 || cnpcplus$copyFailed) return;
            top.cnpcplus.clone.client.CloneEditorClient.begin(this, serverSide, true, tab, getTextField(0).getValue(), compound);
            getButton(91).setEnabled(!top.cnpcplus.clone.client.CloneEditorClient.isPending(this));
            return;
        }
        if (button.id == 0 && (cnpcplus$request != 0 || cnpcplus$copyFailed)) { ci.cancel(); return; }
        if (button.id != 90) return;
        cnpcplus$request = System.nanoTime(); cnpcplus$copyFailed = false;
        boolean enabled = button.getValue() == 1;
        player.getMainHandItem().getOrCreateTag().putBoolean(CloneMounts.COPY_RIDERS, enabled);
        getButton(0).setEnabled(false); getButton(90).setEnabled(false); getButton(91).setEnabled(false);
        WandNpcPacket.setCopyRiders(enabled, cnpcplus$request);
        ci.cancel();
    }

    @Inject(method = "accept", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$waitForCopy(boolean confirm, CallbackInfo ci) {
        if (confirm && (cnpcplus$request != 0 || cnpcplus$copyFailed)) ci.cancel();
    }

    @Inject(method = "setGuiData", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$receiveCopy(CompoundTag reply, CallbackInfo ci) {
        if (!reply.contains("CNPCPlusCopyRequest")) return;
        ci.cancel();
        if (cnpcplus$request == 0 || reply.getLong("CNPCPlusCopyRequest") != cnpcplus$request) return;
        cnpcplus$request = 0;
        cnpcplus$copyFailed = !reply.contains("CNPCPlusClone");
        if (!cnpcplus$copyFailed) compound = reply.getCompound("CNPCPlusClone").copy();
        getButton(0).setEnabled(!cnpcplus$copyFailed); getButton(90).setEnabled(true); getButton(91).setEnabled(!cnpcplus$copyFailed);
    }

    @Override public void m_88315_(GuiGraphics g, int x, int y, float partial) {
        super.m_88315_(g, x, y, partial);
        if (cnpcplus$request != 0 || cnpcplus$copyFailed) g.drawWordWrap(font,
                net.minecraft.network.chat.Component.translatable(cnpcplus$copyFailed ? "cnpcplus.clone.recaptureFailed" : "cnpcplus.clone.recapturing"),
                guiLeft + 4, guiTop + 145, imageWidth - 8, cnpcplus$copyFailed ? 0xFFAA0000 : 0xFF202020);
    }

    @Shadow(remap = false)
    private static int tab;

    @ModifyVariable(method = "buttonEvent", at = @At("STORE"), index = 4, remap = false)
    private int cnpcplus$useSelectedTab(int shadowedAlwaysOne) {
        return tab;
    }
}
