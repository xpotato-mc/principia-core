package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.domain.Binding.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class BindingGameTests {
    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void xpotatoBinding(GameTestHelper h) {
        h.assertValueEqual(StackBinding.resolve(ItemStack.EMPTY), Status.EMPTY, "empty");
        h.assertValueEqual(StackBinding.resolve(new ItemStack(Items.STONE)), Status.UNREGISTERED, "stone");
        h.assertValueEqual(StackBinding.resolve(new ItemStack(Items.BRICK)), new Candidate("mat:copper"), "test tag");
        h.assertValueEqual(StackBinding.resolve(new ItemStack(Items.FLINT)), Status.CONFLICT, "conflicting tags");
        h.assertValueEqual(StackBinding.resolve(new ItemStack(Items.GLASS)), new Exact("mat:glass_raw"), "glass");
        h.assertValueEqual(StackBinding.resolve(new ItemStack(Items.COPPER_INGOT)), new Exact("mat:cu_standard"), "copper");
        ItemStack paper = new ItemStack(Items.PAPER, 16);
        h.assertValueEqual(StackBinding.resolve(paper), new Exact("mat:paper_plain"), "paper");
        paper.set(DataComponents.CUSTOM_NAME, Component.literal("changed"));
        h.assertValueEqual(StackBinding.resolve(paper), Status.UNSUPPORTED_STATE, "modified");
        h.assertValueEqual(paper.getCount(), 16, "read only");
        h.assertTrue(h.getLevel().getServer().getCommands().getDispatcher().getRoot()
                .getChild("xpmaterial") != null, "command not registered");
        h.succeed();
        System.out.println("XP_BINDING_OK");
    }
}
