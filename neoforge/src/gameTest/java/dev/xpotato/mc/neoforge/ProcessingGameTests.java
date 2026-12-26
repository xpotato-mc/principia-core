package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.domain.Planner.*;
import dev.xpotato.mc.materials.Catalog;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class ProcessingGameTests {
    // Only the test rig interprets these markers. Production bindings reject renamed stacks.
    private static ItemStack paper(String name, int count) {
        var stack = new ItemStack(Items.PAPER, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static final class Press extends BarrelBlockEntity {
        long sequence;
        Catalog catalog;
        final SingleBlockPort<Press> port;

        Press(ServerLevel level, BlockPos pos, Catalog initial) {
            super(pos, Blocks.BARREL.defaultBlockState());
            catalog = initial;
            var ink = new Minimum("mat:ink_suitability", "score_0_5", "test:ink", BigDecimal.valueOf(3));
            port = new SingleBlockPort<>(level, this, () -> catalog, ink) {
                protected Input snapshot(Press press) {
                    var in = press.getItem(0);
                    var out = press.getItem(1);
                    String spec = ItemStack.isSameItemSameComponents(in, paper("washed", 1))
                            ? "mat:paper_washed" : ItemStack.isSameItemSameComponents(in, new ItemStack(Items.PAPER))
                            ? "mat:paper_plain" : "";
                    int free = out.isEmpty() ? 64 : ItemStack.isSameItemSameComponents(out, paper("printed", 1))
                            ? out.getMaxStackSize() - out.getCount() : 0;
                    return new Input(1, press.sequence, spec, in.getCount(), free, true);
                }

                protected void apply(Press press, Plan plan) {
                    var next = NonNullList.withSize(press.getContainerSize(), ItemStack.EMPTY);
                    for (int i = 0; i < next.size(); i++) next.set(i, press.getItem(i).copy());
                    next.get(0).shrink(plan.consume());
                    next.set(1, paper("printed", next.get(1).getCount() + plan.produce()));
                    press.setItems(next);
                    press.setChanged();
                }
            };
        }

        @Override public void setChanged() {
            sequence++;
            super.setChanged();
        }
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void xpotatoProcessing(GameTestHelper h) throws IOException {
        Catalog catalog;
        try (var stream = ProcessingGameTests.class.getResourceAsStream("/materials.tsv")) {
            catalog = Catalog.readFixture(new InputStreamReader(stream, StandardCharsets.UTF_8));
        }
        var pos = new BlockPos(0, 1, 0);
        h.setBlock(pos, Blocks.BARREL);
        var level = h.getLevel();
        var far = new BlockPos(1_000_000, 64, 1_000_000);
        var remote = new Press(level, far, catalog);
        remote.setLevel(level);
        h.assertFalse(level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) != null, "test requires unloaded chunk");
        h.assertValueEqual(remote.port.processOne(), Reason.UNAVAILABLE, "unloaded");
        h.assertFalse(level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) != null, "forced chunk load");
        var press = new Press(level, h.absolutePos(pos), catalog);
        level.setBlockEntity(press);
        var port = press.port;
        h.assertValueEqual(port.processOne(), Reason.EMPTY, "empty");
        press.setItem(0, new ItemStack(Items.PAPER));
        h.assertValueEqual(port.processOne(), Reason.QUALITY, "plain");
        press.setItem(0, paper("washed", 2));
        var old = (Plan) port.prepare();
        press.catalog = new Catalog(catalog.revision() + 1, catalog.specs());
        h.assertFalse(port.tryCommit(old), "catalog reload");
        var blocked = (Plan) port.prepare();
        press.setItem(1, new ItemStack(Items.STONE));
        h.assertFalse(port.tryCommit(blocked), "destination changed");
        h.assertValueEqual(port.processOne(), Reason.FULL, "incompatible output");
        h.assertTrue(press.getItem(1).is(Items.STONE), "output overwritten");
        press.setItem(1, paper("printed", 63));
        var aba = (Plan) port.prepare();
        press.setItem(0, new ItemStack(Items.PAPER));
        press.setItem(0, paper("washed", 2));
        h.assertFalse(port.tryCommit(aba), "input replaced and restored");
        var valid = (Plan) port.prepare();
        h.assertFalse(port.tryCommit(new Plan(valid.revision(), valid.expected())), "forged copy");
        h.assertTrue(port.tryCommit(valid), "commit");
        h.assertFalse(port.tryCommit(valid), "duplicate");
        h.assertValueEqual(port.processOne(), Reason.FULL, "full");
        h.assertTrue(ItemStack.matches(press.getItem(0), paper("washed", 1)), "incorrect consumption");
        h.assertTrue(ItemStack.matches(press.getItem(1), paper("printed", 64)), "incorrect yield");
        press.setItem(1, ItemStack.EMPTY);
        h.assertTrue(port.processOne() instanceof Plan, "process last item");
        h.assertTrue(press.getItem(0).isEmpty(), "input remains");
        h.assertTrue(ItemStack.matches(press.getItem(1), paper("printed", 1)), "new stack");
        press.setItem(0, paper("washed", 1));
        var expired = (Plan) port.prepare();
        h.runAfterDelay(2, () -> {
            h.assertFalse(port.tryCommit(expired), "old tick");
            var replaced = (Plan) port.prepare();
            h.assertTrue(ItemStack.matches(press.getItem(0), paper("washed", 1)), "expired plan consumed input");
            var replacement = new Press(level, press.getBlockPos(), catalog);
            level.setBlockEntity(replacement);
            h.assertFalse(port.tryCommit(replaced), "same-position replacement");
            replacement.setItem(0, paper("washed", 1));
            var own = (Plan) replacement.port.prepare();
            h.assertFalse(replacement.port.tryCommit(replaced), "foreign plan");
            h.assertTrue(replacement.port.tryCommit(own), "foreign plan invalidated local plan");
            h.assertValueEqual(port.processOne(), Reason.UNAVAILABLE, "detached");
            h.succeed();
            com.mojang.logging.LogUtils.getLogger().info("XP_PROCESSING_OK");
        });
    }
}
