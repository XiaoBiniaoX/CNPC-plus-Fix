package top.cnpcplus.debug;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Operator tools use the same server-authorized entry for air and block clicks. */
public final class DebugToolItem extends Item {
    private final boolean quests;

    public DebugToolItem(boolean quests) {
        super(new Properties().stacksTo(1));
        this.quests = quests;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) DebugToolPacket.open(server, hand, quests);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() instanceof ServerPlayer player) DebugToolPacket.open(player, context.getHand(), quests);
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
