package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.domain.Binding;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.file.Files;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.SimpleContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class PersistenceGameTests {
    static ItemStack washed(int count) {
        var paper = new ItemStack(Items.PAPER, count);
        paper.set(MaterialComponents.SPEC.get(), Binding.WASHED_PAPER);
        return paper;
    }

    private static ItemStack network(ItemStack stack, RegistryAccess registries) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
        try {
            ItemStack.STREAM_CODEC.encode(buf, stack);
            return ItemStack.STREAM_CODEC.decode(buf);
        } finally {
            buf.release();
        }
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void xpotatoPersistence(GameTestHelper h) throws IOException {
        var access = h.getLevel().registryAccess();
        var plain = new ItemStack(Items.PAPER, 12);
        var before = plain.save(access);
        h.assertValueEqual(StackBinding.resolve(plain), new Binding.Exact("mat:paper_plain"), "plain");
        h.assertTrue(plain.getComponentsPatch().isEmpty() && before.equals(plain.save(access)), "plain changed");

        var batch = washed(12);
        var components = ((CompoundTag) batch.save(access)).getCompound("components");
        h.assertValueEqual(components.size(), 1, "only one component");
        h.assertValueEqual(components.getString("xpotato_core:material_spec_v1"), "mat:paper_washed", "v1 key");
        var part = batch.split(4);
        h.assertTrue(ItemStack.matches(part, washed(4)) && ItemStack.matches(batch, washed(8)), "split");
        h.assertTrue(ItemStack.isSameItemSameComponents(part, washed(1)), "independent batches");
        h.assertFalse(ItemStack.isSameItemSameComponents(plain, part), "different grades");

        var inventory = new SimpleContainer(2);
        inventory.addItem(washed(60));
        inventory.addItem(plain.copy());
        h.assertTrue(inventory.addItem(part.copy()).isEmpty(), "same grade did not merge");
        h.assertTrue(ItemStack.matches(inventory.getItem(0), washed(64)), "wrong merged stack");
        h.assertTrue(ItemStack.matches(inventory.getItem(1), plain), "plain stack changed");

        var future = washed(2);
        future.set(MaterialComponents.SPEC.get(), "addon:future_paper");
        var pos = h.absolutePos(new BlockPos(0, 1, 0));
        var state = Blocks.BARREL.defaultBlockState();
        var barrel = new BarrelBlockEntity(pos, state);
        barrel.setItem(0, plain);
        barrel.setItem(1, part);
        barrel.setItem(2, future);
        var file = Files.createTempFile("xp-core-paper-", ".nbt");
        CompoundTag saved;
        try {
            NbtIo.write((CompoundTag) before, file);
            long plainBytes = Files.size(file);
            NbtIo.write((CompoundTag) washed(12).save(access), file);
            long washedBytes = Files.size(file);
            NbtIo.write((CompoundTag) washed(64).save(access), file);
            h.assertValueEqual(Files.size(file), washedBytes, "stack size changed storage cost");
            com.mojang.logging.LogUtils.getLogger().info("Paper NBT bytes plain={} washed={}", plainBytes, washedBytes);
            NbtIo.write(barrel.saveWithFullMetadata(access), file);
            saved = NbtIo.read(file);
        } finally {
            Files.deleteIfExists(file);
        }
        var loaded = (BarrelBlockEntity) BlockEntity.loadStatic(pos, state, saved, access);
        h.assertTrue(loaded != null, "barrel load");
        for (int i = 0; i < 3; i++) {
            var original = barrel.getItem(i);
            var restored = loaded.getItem(i);
            h.assertTrue(ItemStack.matches(restored, original), "barrel slot " + i);
            h.assertTrue(ItemStack.matches(network(restored, access), original), "network slot " + i);
        }
        h.assertValueEqual(StackBinding.resolve(loaded.getItem(1)), new Binding.Exact(Binding.WASHED_PAPER), "washed");
        h.assertValueEqual(StackBinding.resolve(loaded.getItem(2)), Binding.Status.UNKNOWN_SPEC, "unknown fallback");
        h.assertValueEqual(loaded.getItem(2).get(MaterialComponents.SPEC.get()), "addon:future_paper", "id retained");

        var wrong = new ItemStack(Items.GLASS);
        wrong.set(MaterialComponents.SPEC.get(), Binding.WASHED_PAPER);
        h.assertValueEqual(StackBinding.resolve(wrong), Binding.Status.UNSUPPORTED_STATE, "wrong item");
        var renamed = washed(1);
        renamed.set(DataComponents.CUSTOM_NAME, Component.literal("washed"));
        h.assertValueEqual(StackBinding.resolve(renamed), Binding.Status.UNSUPPORTED_STATE, "extra changes");
        h.succeed();
        com.mojang.logging.LogUtils.getLogger().info("XP_PERSISTENCE_OK");
    }
}
