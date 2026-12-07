package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.TraderPager;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.Container;
import noppes.npcs.client.gui.roles.GuiNpcTraderSetup;
import noppes.npcs.client.gui.util.GuiContainerNPCInterface;
import noppes.npcs.roles.RoleTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiContainerNPCInterface.class, remap = false)
public abstract class MixinGuiTraderGridLayout extends GuiContainer {
    @Unique private float cnpcplus$scaleX = 1, cnpcplus$scaleY = 1;
    protected MixinGuiTraderGridLayout(Container menu) { super(menu); }

    @Inject(method = "func_73866_w_", at = @At("HEAD"), require = 1)
    private void cnpcplus$size(CallbackInfo ci) {
        RoleTrader role = TraderGrid.role(inventorySlots);
        if (role == null) return;
        boolean setup = (Object) this instanceof GuiNpcTraderSetup;
        xSize = (setup ? 420 : 223) + (TraderPager.getColumns(role) - 3) * (setup ? 94 : 72);
        ySize = (setup ? 246 : 224) + (TraderPager.getRows(role) - 6) * (setup ? 22 : 21);
        ScaledResolution resolution = new ScaledResolution(mc);
        int actualWidth = resolution.getScaledWidth(), actualHeight = resolution.getScaledHeight();
        float scale = Math.min(1, Math.min((actualWidth - 12F) / xSize, (actualHeight - 36F) / ySize));
        // Native handleMouseInput uses width/height, so clicks, dragging and release share this canvas.
        width = (int)Math.ceil(actualWidth / scale); height = (int)Math.ceil(actualHeight / scale);
        cnpcplus$scaleX = (float)actualWidth / width; cnpcplus$scaleY = (float)actualHeight / height;
    }

    @ModifyVariable(method = "func_73863_a", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private int cnpcplus$mouseX(int x) { return (int)(x / cnpcplus$scaleX); }
    @ModifyVariable(method = "func_73863_a", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 1)
    private int cnpcplus$mouseY(int y) { return (int)(y / cnpcplus$scaleY); }
    @Inject(method = "func_73863_a", at = @At("HEAD"), require = 1)
    private void cnpcplus$begin(int x, int y, float partial, CallbackInfo ci) {
        GlStateManager.pushMatrix(); GlStateManager.scale(cnpcplus$scaleX, cnpcplus$scaleY, 1);
    }
    @Inject(method = "func_73863_a", at = @At("RETURN"), require = 1)
    private void cnpcplus$end(int x, int y, float partial, CallbackInfo ci) { GlStateManager.popMatrix(); }
}
