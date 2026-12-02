package top.cnpcplus.mixin;

import java.util.HashMap;
import java.util.LinkedHashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import noppes.npcs.controllers.TransportController;
import noppes.npcs.controllers.data.TransportCategory;
import noppes.npcs.controllers.data.TransportLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpcplus.transport.TransportLocationIndex;
import top.cnpcplus.transport.network.PacketTransportMetaResponse;

@Mixin(value = TransportController.class, remap = false)
public abstract class MixinTransportControllerLocationIndex {
    @Shadow private HashMap<Integer, TransportLocation> locations;
    @Shadow public HashMap<Integer, TransportCategory> categories;
    @Shadow public abstract void saveCategories();

    @Inject(method = "setLocation", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$setLocation(TransportLocation location, CallbackInfo ci) {
        TransportLocationIndex.put(locations, categories, location);
        ci.cancel();
    }

    // Keep native ID/name allocation; only keep both indexes consistent before native persistence.
    @Redirect(method = "saveLocation", at = @At(value = "INVOKE",
            target = "Ljava/util/HashMap;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"), require = 2)
    private Object cnpcplus$saveLocation(HashMap<Integer, TransportLocation> map, Object key, Object value) {
        Object previous = map.get(key);
        TransportLocationIndex.put(locations, categories, (TransportLocation) value);
        return previous;
    }

    // An editor opened before deletion can still submit the removed ID; native code dereferences it.
    @ModifyVariable(method = "saveLocation", at = @At("HEAD"), argsOnly = true, require = 1)
    private CompoundTag cnpcplus$missingLocationId(CompoundTag data) {
        if (data == null) return data;
        if (data.contains("Id") && locations.containsKey(data.getInt("Id"))) return data;
        CompoundTag copy = data.copy();
        copy.putInt("Id", -1);
        return copy;
    }

    @Inject(method = "removeLocation", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$removeEveryIndex(int id, CallbackInfoReturnable<TransportLocation> cir) {
        TransportLocation removed = TransportLocationIndex.remove(locations, categories, id);
        if (removed != null) saveCategories();
        cnpcplus$notifyDeleted(new int[]{id});
        cir.setReturnValue(removed);
    }

    @Inject(method = "removeCategory", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$removeCategory(int id, CallbackInfo ci) {
        ci.cancel();
        TransportCategory category = categories.get(id);
        if (categories.size() == 1 || category == null) return;
        var ids = new LinkedHashSet<>(category.locations.keySet());
        for (TransportLocation location : locations.values()) {
            if (location.category == category) ids.add(location.id);
        }
        for (int location : ids) TransportLocationIndex.remove(locations, categories, location);
        categories.remove(id);
        saveCategories();
        cnpcplus$notifyDeleted(ids.stream().mapToInt(Integer::intValue).toArray());
    }

    @Unique private void cnpcplus$notifyDeleted(int[] ids) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || ids.length == 0) return;
        CompoundTag update = new CompoundTag();
        update.putIntArray("Deleted", ids);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (NetworkRegistry.hasChannel(player.connection, PacketTransportMetaResponse.TYPE.id())) {
                PacketDistributor.sendToPlayer(player, new PacketTransportMetaResponse(update, true));
            }
        }
    }
}
