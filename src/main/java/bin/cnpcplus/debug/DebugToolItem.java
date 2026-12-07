package bin.cnpcplus.debug;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import noppes.npcs.CustomItems;

@Mod.EventBusSubscriber(modid = "cnpcplus")
public final class DebugToolItem extends Item {
    public static final DebugToolItem QUEST_WAND = new DebugToolItem(true, "quest_wand");
    public static final DebugToolItem FACTION_WAND = new DebugToolItem(false, "faction_wand");
    private final boolean quests;
    private DebugToolItem(boolean quests, String name) {
        this.quests = quests;
        setRegistryName("cnpcplus", name); setTranslationKey("cnpcplus." + name);
        setMaxStackSize(1); setCreativeTab(CustomItems.tab);
    }
    @SubscribeEvent public static void register(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(QUEST_WAND, FACTION_WAND);
    }
    @Override public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (player instanceof EntityPlayerMP) DebugToolPacket.open((EntityPlayerMP) player, hand, quests);
        return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }
    @Override public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                               EnumFacing face, float x, float y, float z) {
        return onItemRightClick(world, player, hand).getType();
    }
}
