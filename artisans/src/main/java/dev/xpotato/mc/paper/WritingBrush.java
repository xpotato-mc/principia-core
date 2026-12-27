package dev.xpotato.mc.paper;

import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

final class WritingBrush extends Item {
    WritingBrush(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var brush = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !player.isAlive())
            return InteractionResultHolder.pass(brush);
        if (level.isClientSide) return InteractionResultHolder.success(brush);
        var paper = player.getOffhandItem();
        var inv = player.getInventory();
        int slot = findInk(inv);
        var ink = slot < 0 ? ItemStack.EMPTY : inv.getItem(slot);
        int empty = inv.getFreeSlot();
        var plan = WritingPlan.decide(level.getGameRules().getBoolean(GameRules.RULE_REDUCEDDEBUGINFO),
                PaperMod.inkScore(paper), paper.getCount(), ink.getCount(), player.isCreative(), empty >= 0);
        switch (plan) {
            case RESTRICTED, PAPER, BLEED, INK, FULL -> {
                String key = "writing.xpotato_paper." + plan.name().toLowerCase(Locale.ROOT);
                player.displayClientMessage(Component.translatable(key), true);
                return InteractionResultHolder.fail(brush);
            }
            default -> {}
        }

        var note = new ItemStack(PaperMod.FIELD_NOTE.get());
        var pos = player.blockPosition();
        note.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal(level.dimension().location().toString()),
                Component.literal("X " + pos.getX() + "   Y " + pos.getY() + "   Z " + pos.getZ()))));
        if (!player.isCreative()) {
            paper.shrink(1);
            ink.shrink(1);
        }
        if (plan == WritingPlan.OFFHAND) player.setItemInHand(InteractionHand.OFF_HAND, note);
        else inv.setItem(plan == WritingPlan.INK_SLOT ? slot : empty, note);
        inv.setChanged();
        if (!player.isCreative()) brush.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        player.getCooldowns().addCooldown(this, 20);
        player.displayClientMessage(Component.translatable("writing.xpotato_paper.done", pos.toShortString()), true);
        return InteractionResultHolder.consume(brush);
    }

    private static int findInk(Inventory inv) {
        int first = -1;
        for (int i = 0; i < inv.items.size(); i++) {
            var stack = inv.getItem(i);
            if (stack.is(PaperMod.INK.get()) && stack.getComponentsPatch().isEmpty()) {
                if (stack.getCount() == 1) return i;
                if (first == -1) first = i;
            }
        }
        return first;
    }
}
