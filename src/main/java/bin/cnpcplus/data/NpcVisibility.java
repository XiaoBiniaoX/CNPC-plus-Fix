package bin.cnpcplus.data;

import bin.cnpcplus.craftingview.RecipeAvailability;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.CustomItems;
import noppes.npcs.controllers.data.Availability;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.data.DataDisplay;

/** The 1.20.1 VisibleAvailability contract, using CNPC's existing player-data sync. */
public final class NpcVisibility {
    private static final Map<DataDisplay, Availability> CONDITIONS = Collections.synchronizedMap(new WeakHashMap<>());

    private NpcVisibility() {}

    public static Availability get(DataDisplay display) {
        return CONDITIONS.computeIfAbsent(display, ignored -> new Availability());
    }

    public static void read(DataDisplay display, NBTTagCompound tag) {
        CONDITIONS.put(display, RecipeAvailability.read(tag.getCompoundTag("VisibleAvailability")));
    }

    public static void write(DataDisplay display, NBTTagCompound tag) {
        tag.setTag("VisibleAvailability", get(display).writeToNBT(new NBTTagCompound()));
    }

    public static boolean isVisibleTo(DataDisplay display, EntityPlayer player) {
        boolean available = RecipeAvailability.allows(get(display), player);
        return display.getVisible() == 1 ? !available : available;
    }

    public static boolean hidden(EntityNPCInterface npc, EntityPlayer player) {
        return player != null && !player.isSpectator() && player.getHeldItemMainhand().getItem() != CustomItems.wand
                && !isVisibleTo(npc.display, player);
    }

    public static boolean hiddenFromTarget(EntityNPCInterface npc, EntityLivingBase target) {
        return target instanceof EntityPlayer && hidden(npc, (EntityPlayer) target);
    }
}
