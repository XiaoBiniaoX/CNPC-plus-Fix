package top.cnpcplus.bard.client;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import noppes.npcs.client.gui.roles.GuiNpcBard;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.roles.JobBard;
import noppes.npcs.shared.client.gui.components.GuiBasic;
import top.cnpcplus.config.CnpcPlusConfigData;
import top.cnpcplus.shader.ShaderInstance;
import top.cnpcplus.shader.client.ClientShaders;
import top.cnpcplus.wand.WandTools;

/** Editor-only effects share the safe post pipeline, without occupying script controller slots. */
public final class BardRangeOverlay {
    public static final String SHADER = "cnpcplus:post/bard_range";
    private static final Map<UUID, ShaderInstance> INSTANCES = new LinkedHashMap<>();
    private BardRangeOverlay() {}

    public static void clear() { INSTANCES.clear(); }
    public static boolean isActive(String id) {
        return id.equals(SHADER) && INSTANCES.values().stream().anyMatch(ShaderInstance::isActive);
    }

    public static Collection<ShaderInstance> instances() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !CnpcPlusConfigData.BardWandRange.get()
                || !(WandTools.showsHitboxes(mc.player.getMainHandItem())
                || WandTools.showsHitboxes(mc.player.getOffhandItem()))) {
            clear();
            return INSTANCES.values();
        }
        Screen screen = mc.screen;
        while (screen instanceof GuiBasic basic && basic.hasSubGui()) screen = basic.getSubGui();
        var keep = new HashSet<UUID>();
        float partial = mc.isPaused() ? 0 : mc.getFrameTime();
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof EntityNPCInterface npc) || npc.isRemoved()
                    || !WandTools.inRange(npc.distanceToSqr(mc.player)) || !(npc.job instanceof JobBard bard)) continue;
            int min = bard.minRange, max = bard.maxRange;
            if (screen instanceof GuiNpcBard editor && editor.npc == npc) {
                // Read current fields without committing partial input to the job or server.
                if (editor.getTextField(2) != null) min = Mth.clamp(Mth.getInt(editor.getTextField(2).getValue(), min), 0, 512);
                if (editor.getTextField(3) != null) max = Mth.clamp(Mth.getInt(editor.getTextField(3).getValue(), max), 0, 512);
                max = Math.max(min, max); // Match the native editor's save rule.
            }
            keep.add(npc.getUUID());
            ShaderInstance effect = INSTANCES.computeIfAbsent(npc.getUUID(), id ->
                    new ShaderInstance(UUID.randomUUID(), ClientShaders.MANAGER.get(SHADER), "post"));
            var box = npc.getBoundingBox();
            var center = box.getCenter().add(npc.getPosition(partial).subtract(npc.position()));
            effect.setUniform("WorldPosition", new double[]{center.x, center.y, center.z});
            float x = (float)box.getXsize() / 2, y = (float)box.getYsize() / 2, z = (float)box.getZsize() / 2;
            effect.setVec3("StartHalfSize", x + min, y + min / 2, z + min);
            effect.setVec3("StopHalfSize", x + max, y + max / 2, z + max);
            effect.setBool("ShowStop", bard.hasOffRange);
        }
        INSTANCES.keySet().retainAll(keep);
        return INSTANCES.values();
    }
}
