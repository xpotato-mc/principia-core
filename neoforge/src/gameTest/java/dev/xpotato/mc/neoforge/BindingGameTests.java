package dev.xpotato.mc.neoforge;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.UUID;
import net.minecraft.commands.CommandSource;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.common.util.FakePlayer;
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
    public static void xpotatoBinding(GameTestHelper h) throws CommandSyntaxException {
        h.assertValueEqual(StackBinding.resolve(ItemStack.EMPTY), Status.EMPTY, "empty");
        h.assertValueEqual(TimberBinding.species(new ItemStack(Items.OAK_LOG)).orElseThrow(),
                dev.xpotato.mc.materials.Timber.Species.OAK,"ordinary oak");
        h.assertTrue(TimberBinding.species(new ItemStack(Items.OAK_PLANKS)).isEmpty(),"not logs");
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
        ItemStack brick = new ItemStack(Items.BRICK);
        brick.set(DataComponents.CUSTOM_NAME, Component.literal("changed"));
        h.assertValueEqual(StackBinding.resolve(brick), Status.UNSUPPORTED_STATE, "modified tag");

        var server = h.getLevel().getServer();
        var dispatcher = server.getCommands().getDispatcher();
        var output = new CommandSource() {
            String message;
            public void sendSystemMessage(Component text) { message = text.getString(); }
            public boolean acceptsSuccess() { return true; }
            public boolean acceptsFailure() { return true; }
            public boolean shouldInformAdmins() { return false; }
        };
        var console = server.createCommandSourceStack().withSource(output);
        h.assertValueEqual(dispatcher.execute("xpmaterial", console), 0, "console");
        h.assertValueEqual(output.message, Component.translatable("permissions.requires.player").getString(), "console error");
        output.message = "";
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "BindingTest"));
        var source = console.withEntity(player).withPermission(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER));
        h.assertValueEqual(dispatcher.execute("xpmaterial", source), 1, "exact return");
        h.assertValueEqual(output.message, "spec = mat:paper_plain", "exact message");
        output.message = "";
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRICK));
        h.assertValueEqual(dispatcher.execute("xpmaterial", source), 0, "candidate return");
        h.assertValueEqual(output.message.startsWith("candidate = mat:copper\nreference = mat:cu_reference "), true, "candidate message");
        h.assertValueEqual(output.message.contains("mat:density = 8960 kg/m3 [mat:solid_room_temperature]"), true, "reference and condition");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COPPER_INGOT));
        h.assertValueEqual(dispatcher.execute("xpmaterial", source), 1, "exact copper return");
        h.assertValueEqual(output.message.startsWith("spec = mat:cu_standard\nreference = mat:cu_reference "), true, "grade separate from element");
        for (ItemStack stack : java.util.List.of(ItemStack.EMPTY, brick, new ItemStack(Items.FLINT), new ItemStack(Items.STONE))) {
            output.message = "";
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            h.assertValueEqual(dispatcher.execute("xpmaterial", source), 0, "status return");
            h.assertValueEqual(output.message, ((Status) StackBinding.resolve(stack)).name(), "status message");
        }
        h.succeed();
        com.mojang.logging.LogUtils.getLogger().info("XP_BINDING_OK");
    }
}
