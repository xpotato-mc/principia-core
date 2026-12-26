package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.domain.MetalRecipe;
import dev.xpotato.mc.domain.MetalRecipe.*;
import java.io.*;
import java.nio.file.Files;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class YieldGameTests {
    private static final ResourceLocation ID = ResourceLocation.parse("test:roll");

    private static ItemStack token(String name, int count) {
        var stack = new ItemStack(Items.PAPER, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static final class Roller extends BarrelBlockEntity {
        Roller(BlockPos pos) { super(pos, Blocks.BARREL.defaultBlockState()); }

        final MetalPort<Roller> port = new MetalPort<>(this) {
            protected String machine() { return "test:roller"; }
            protected int tier() { return 1; }
            protected NonNullList<ItemStack> slots() { return getItems(); }
            protected ItemStack product() { return token("plate", 1); }
            protected ItemStack scrap() { return token("scrap", 1); }
            protected boolean accepts(MetalRecipe r) {
                return r.metal().equals("mat:copper") && r.input().equals("mat:cu_standard") && r.inputMu() == 144
                        && r.product().equals("test:cu_plate") && r.productSize() == 144
                        && r.scrap().equals("test:cu_scrap") && r.scrapSize() == 18;
            }
        };
    }

    private static void stopped(GameTestHelper h, Roller roller, int count, Stop expected) {
        var access = h.getLevel().registryAccess();
        var before = roller.saveWithFullMetadata(access);
        h.assertValueEqual(roller.port.process(ID, count), expected, "stop");
        h.assertValueEqual(roller.saveWithFullMetadata(access), before, "failed operation modified state");
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void xpotatoRoll(GameTestHelper h) throws IOException {
        String data;
        try (var stream = YieldGameTests.class.getResourceAsStream("/data/test/xpotato_core/metal/roll.json")) {
            data = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        var level = h.getLevel();
        h.assertValueEqual(MetalRecipes.parse(ID.toString(), new StringReader(data)),
                MetalRecipes.find(level.getServer(), ID).orElseThrow(), "recipe loading");
        for (String bad : new String[]{data.replace("108", "109"), data.replace("108", "108.5"),
                data.replace("108", "4294967404"), data.replace("{", "{\"revision\":1,")}) {
            try {
                MetalRecipes.parse(ID.toString(), new StringReader(bad));
                throw new AssertionError("accepted invalid recipe");
            } catch (IllegalArgumentException expected) { }
        }
        var access = level.registryAccess();
        var relative = new BlockPos(0, 1, 0);
        h.setBlock(relative, Blocks.BARREL);
        var roller = new Roller(h.absolutePos(relative));
        level.setBlockEntity(roller);
        roller.setItem(0, new ItemStack(Items.COPPER_INGOT, 4));
        h.assertValueEqual(roller.port.process(ResourceLocation.parse("test:missing"), 1),
                Stop.NO_RECIPE, "missing definition");
        var one = (Plan) roller.port.process(ID, 1);
        h.assertValueEqual(one.next().product(), 108, "first carry");
        h.assertTrue(roller.getItem(1).isEmpty(), "premature plate");
        h.assertTrue(ItemStack.matches(roller.getItem(2), token("scrap", 1)), "scrap");

        var path = Files.createTempFile("xp-roller-", ".nbt");
        var restored = new Roller(roller.getBlockPos());
        try {
            NbtIo.write(roller.saveWithFullMetadata(access), path);
            restored.loadWithComponents(NbtIo.read(path), access);
        } finally {
            Files.deleteIfExists(path);
        }
        level.setBlockEntity(restored);
        h.assertValueEqual(roller.port.process(ID, 1), Stop.UNAVAILABLE, "detached roller");
        restored.setItem(2, token("scrap", 64));
        stopped(h, restored, 1, Stop.SCRAP_FULL);
        restored.setItem(2, token("scrap", 1));
        restored.setItem(1, new ItemStack(Items.STONE));
        stopped(h, restored, 1, Stop.PRODUCT_FULL);
        restored.setItem(1, ItemStack.EMPTY);
        var tag = restored.getPersistentData().getCompound(MetalPort.FIELD);
        var original = tag.copy();
        tag.putString("key", "different definition");
        stopped(h, restored, 1, Stop.INCOMPATIBLE_CARRY);
        tag.remove("product");
        stopped(h, restored, 1, Stop.INCOMPATIBLE_CARRY);
        restored.getPersistentData().put(MetalPort.FIELD, original);

        var three = (Plan) restored.port.process(ID, 3);
        h.assertValueEqual(three.next(), Carry.EMPTY, "carry after four inputs");
        h.assertTrue(!restored.getPersistentData().contains(MetalPort.FIELD), "stale residue");
        h.assertValueEqual(one.lossMu() + three.lossMu(), 72L, "loss");
        h.assertTrue(restored.getItem(0).isEmpty(), "inputs");
        h.assertTrue(ItemStack.matches(restored.getItem(1), token("plate", 3)), "plates");
        h.assertTrue(ItemStack.matches(restored.getItem(2), token("scrap", 4)), "scraps");
        stopped(h, restored, 1, Stop.SHORT_INPUT);
        h.succeed();
        com.mojang.logging.LogUtils.getLogger().info("XP_YIELD_OK");
    }
}
