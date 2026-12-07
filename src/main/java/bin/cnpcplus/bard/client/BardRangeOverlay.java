package bin.cnpcplus.bard.client;

import bin.cnpcplus.config.CnpcPlusConfig;
import bin.cnpcplus.shader.ShaderInstance;
import bin.cnpcplus.shader.client.ClientShaders;
import com.google.common.primitives.Ints;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import noppes.npcs.CustomItems;
import noppes.npcs.client.gui.roles.GuiNpcBard;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.client.gui.util.GuiNpcTextField;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.roles.JobBard;

/** Local editor effects use the shared post pipeline without occupying script slots. */
public final class BardRangeOverlay {
    public static final String SHADER = "cnpcplus:post/bard_range";
    private static final Map<UUID, ShaderInstance> INSTANCES = new LinkedHashMap<>();
    private BardRangeOverlay() {}
    public static void clear() { INSTANCES.clear(); }
    public static boolean isActive(String id) {
        return SHADER.equals(id) && INSTANCES.values().stream().anyMatch(ShaderInstance::isActive);
    }
    public static Collection<ShaderInstance> instances() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null || !CnpcPlusConfig.bardWandRange()
                || !(wand(mc.player.getHeldItemMainhand()) || wand(mc.player.getHeldItemOffhand()))) {
            clear(); return INSTANCES.values();
        }
        GuiScreen screen = mc.currentScreen;
        if (screen instanceof GuiNPCInterface && ((GuiNPCInterface)screen).hasSubGui())
            screen = ((GuiNPCInterface)screen).getSubGui();
        Set<UUID> keep = new HashSet<>();
        float partial = mc.isGamePaused() ? 0 : mc.getRenderPartialTicks();
        for (Entity entity : mc.world.loadedEntityList) {
            if (!(entity instanceof EntityNPCInterface) || entity.isDead || entity.getDistanceSq(mc.player) > 900) continue;
            EntityNPCInterface npc = (EntityNPCInterface)entity;
            if (!(npc.jobInterface instanceof JobBard)) continue;
            JobBard bard = (JobBard)npc.jobInterface;
            int min = bard.minRange, max = bard.maxRange;
            if (screen instanceof GuiNpcBard && ((GuiNpcBard)screen).npc == npc) {
                GuiNpcBard editor = (GuiNpcBard)screen;
                min = range(editor.getTextField(2), min);
                max = range(editor.getTextField(3), max);
                max = Math.max(min, max);
            }
            keep.add(npc.getUniqueID());
            ShaderInstance effect = INSTANCES.computeIfAbsent(npc.getUniqueID(), id ->
                    new ShaderInstance(UUID.randomUUID(), ClientShaders.MANAGER.get(SHADER), "post"));
            AxisAlignedBB box = npc.getEntityBoundingBox();
            effect.setUniform("WorldPosition", new double[]{(box.minX + box.maxX) / 2 + (npc.lastTickPosX - npc.posX) * (1 - partial),
                    (box.minY + box.maxY) / 2 + (npc.lastTickPosY - npc.posY) * (1 - partial),
                    (box.minZ + box.maxZ) / 2 + (npc.lastTickPosZ - npc.posZ) * (1 - partial)});
            float x = (float)(box.maxX - box.minX) / 2, y = (float)(box.maxY - box.minY) / 2, z = (float)(box.maxZ - box.minZ) / 2;
            effect.setVec3("StartHalfSize", x + min, y + min / 2f, z + min);
            effect.setVec3("StopHalfSize", x + max, y + max / 2f, z + max);
            effect.setBool("ShowStop", bard.hasOffRange);
        }
        INSTANCES.keySet().retainAll(keep);
        return INSTANCES.values();
    }
    private static int range(GuiNpcTextField field, int saved) {
        // While typing, empty / partial / overflowing numbers are not committed values.
        Integer value = field == null ? null : Ints.tryParse(field.getText());
        return value == null ? saved : Math.max(2, Math.min(512, value));
    }
    private static boolean wand(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() == CustomItems.wand || stack.getItem() == CustomItems.cloner || stack.getItem() == CustomItems.scripter);
    }
}
