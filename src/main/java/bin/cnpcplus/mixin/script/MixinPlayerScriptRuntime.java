package bin.cnpcplus.mixin.script;

import bin.cnpcplus.playerdata.PlayerScriptOwnerAccess;
import bin.cnpcplus.script.ScriptPageState;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import noppes.npcs.api.NpcAPI;
import noppes.npcs.api.entity.IPlayer;
import noppes.npcs.controllers.ScriptContainer;
import noppes.npcs.controllers.data.PlayerScriptData;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Player handlers have an additional failed-page cache outside ScriptContainer. */
@Mixin(value = PlayerScriptData.class, remap = false)
public abstract class MixinPlayerScriptRuntime implements PlayerScriptOwnerAccess {
    @Shadow private List<ScriptContainer> scripts;
    @Shadow private static List<Integer> errored;
    @Shadow private Player player;
    @Shadow private IPlayer playerAPI;

    @Override
    public void cnpcplus$setPlayer(Player player) {
        this.player = player;
        this.playerAPI = null;
    }

    @Inject(method = "getPlayer", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$currentPlayer(CallbackInfoReturnable<IPlayer> cir) {
        // The original playerAPI field keeps the first wrapper forever. Events need the
        // wrapper for the current Player instance, especially after respawn.
        cir.setReturnValue((IPlayer) NpcAPI.Instance().getIEntity(this.player));
    }

    @Inject(method = "runScript", at = @At("HEAD"), require = 1)
    private void cnpcplus$refreshPages(CallbackInfo ci) {
        for (int i = 0; i < scripts.size(); i++) {
            var state = ScriptPageState.of(scripts.get(i)); state.refresh();
            if (state.takeReset()) errored.remove(Integer.valueOf(i));
        }
    }
}
