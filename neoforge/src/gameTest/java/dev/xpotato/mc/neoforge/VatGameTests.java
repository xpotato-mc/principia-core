package dev.xpotato.mc.neoforge;

import com.mojang.authlib.GameProfile;
import dev.xpotato.mc.domain.Binding;
import dev.xpotato.mc.domain.Atmosphere;
import dev.xpotato.mc.domain.TimedJob;
import java.util.Optional;
import dev.xpotato.mc.paper.*;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class VatGameTests {
    private static void drying(GameTestHelper h) {
        var warm = Optional.of(new Atmosphere(0, 303.15, 101325, .3, 0, 0, 0));
        var humid = Optional.of(new Atmosphere(0, 303.15, 101325, .85, 0, 0, 0));
        var cold = Optional.of(new Atmosphere(0, 278.15, 101325, .3, 0, 0, 0));
        for (var recipe : java.util.List.of(Vat.V1, Vat.V2)) {
            for (var air : java.util.List.of(warm, humid, cold, Optional.<Atmosphere>empty())) {
                var run = new TimedJob(recipe);
                int ticks = 0, probes = 0;
                while (run.phase() != TimedJob.Phase.READY && ticks < 301) {
                    if (VatDrying.due(run)) probes++;
                    if (ticks == 100) {
                        h.assertTrue(run.elapsed() == 100, "soaking time");
                        run.togglePause();
                        h.assertTrue(!VatDrying.advance(run, true, air), "paused drying");
                        run.togglePause();
                        h.assertTrue(!VatDrying.advance(run, false, air) && run.elapsed() == 100, "inactive drying");
                    }
                    VatDrying.advance(run, true, air);
                    ticks++;
                    if (ticks == 101) {
                        run = new TimedJob(recipe, run.id(), run.elapsed(), run.paused());
                        h.assertTrue(!VatDrying.due(run), "no bonus after checkpoint reload");
                    }
                }
                h.assertTrue(probes == (recipe == Vat.V2 ? 8 : 0), "bounded weather reads");
                h.assertTrue(ticks == (recipe == Vat.V2 && air.equals(warm) ? 260 : 300), "drying duration");
            }
        }
    }

    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty", timeoutTicks=420)
    public static void vatLifecycle(GameTestHelper h) {
        drying(h);
        var level = h.getLevel();
        var rel = new BlockPos(0, 1, 0);
        var pos = h.absolutePos(rel);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "VatTest"));
        var hand = InteractionHand.MAIN_HAND;
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        h.assertTrue(level.getServer().getRecipeManager().byKey(ResourceLocation.parse("xpotato_paper:vat")).isPresent(), "recipe");
        class Fixture {
            void use(ItemStack stack) {
                player.setItemInHand(hand, stack);
                var state = level.getBlockState(pos);
                if (stack.isEmpty()) state.useWithoutItem(level, player, hit);
                else state.useItemOn(stack, level, player, hand, hit);
            }
            VatView view() {
                var owner = (Vat) level.getBlockEntity(pos);
                var packet = owner.getUpdatePacket();
                var tag = packet.getTag();
                h.assertTrue(tag.getAllKeys().equals(java.util.Set.of("stage", "elapsed", "paused")), "private data in HUD");
                var mirror = PaperMod.VAT.get().newBlockEntity(pos, level.getBlockState(pos));
                h.assertTrue(mirror.display() == VatView.WAITING, "display waits for initial sync");
                mirror.handleUpdateTag(owner.getUpdateTag(level.registryAccess()), level.registryAccess());
                var initial = mirror.display();
                mirror.onDataPacket(null, packet, level.registryAccess());
                h.assertTrue(initial.equals(mirror.display()), "chunk and packet differ");
                return initial;
            }
            void stage(int n) {
                h.assertTrue(view().stage() == n, "display stage " + n);
                h.assertTrue(level.getBlockState(pos).getValue(VatBlock.STAGE) == n, "expected stage " + n);
            }
            void start() {
                h.setBlock(rel, PaperMod.VAT.get());
                stage(0);
                use(new ItemStack(Items.WATER_BUCKET));
                h.assertTrue(player.getMainHandItem().is(Items.BUCKET), "bucket");
                use(new ItemStack(Items.SUGAR_CANE, 2));
                stage(1);
                h.assertTrue(player.getMainHandItem().getCount() == 2, "short input");
                use(new ItemStack(Items.SUGAR_CANE, 4));
                stage(2);
                h.assertTrue(player.getMainHandItem().getCount() == 1, "reserve three");
            }
            void washed(ItemStack stack) {
                h.assertTrue(PaperMod.inkScore(stack) == 3 && PaperMod.inkScore(new ItemStack(Items.PAPER)) == 0
                        && PaperMod.inkScore(new ItemStack(Items.STICK)) == -1, "paper quality");
                h.assertTrue(stack.getCount() == 3 && new Binding.Exact(Binding.WASHED_PAPER)
                        .equals(StackBinding.resolve(stack)), "washed output");
            }
            void remove(int cane, int paper) {
                level.destroyBlock(pos, true);
                int raw = 0, finished = 0, vats = 0;
                for (var entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos))) {
                    var stack = entity.getItem();
                    if (stack.is(Items.SUGAR_CANE)) raw += stack.getCount();
                    if (stack.is(Items.PAPER)) { washed(stack); finished += stack.getCount(); }
                    if (stack.is(PaperMod.VAT.get().asItem())) vats += stack.getCount();
                    entity.discard();
                }
                h.assertTrue(raw == cane && finished == paper && vats == 1, "drops " + raw + "/" + finished + "/" + vats);
            }
        }
        var f = new Fixture();
        f.start();
        f.remove(3, 0);
        f.start();
        h.runAtTickTime(8, () -> {
            f.use(ItemStack.EMPTY);
            h.assertTrue(f.view().paused() && f.view().seconds() == 15, "pause HUD");
            var old = level.getBlockEntity(pos);
            var saved = old.saveWithFullMetadata(level.registryAccess());
            var data = saved.getCompound("vat");
            h.assertTrue(data.getInt("revision") == 2, "new drying recipe");
            h.assertTrue(data.getBoolean("paused") && data.getInt("elapsed") > 0, "paused in progress");
            level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess()));
            h.assertTrue(!SingleBlockPort.active(level, old), "old owner");
            h.runAfterDelay(10, () -> {
                var now = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
                h.assertTrue(now.getCompound("vat").equals(data), "paused reload");
                f.use(ItemStack.EMPTY);
                h.assertTrue(!f.view().paused(), "resume HUD");
            });
        });
        h.runAtTickTime(125, () -> f.stage(3));
        h.runAtTickTime(320, () -> {
            f.stage(4);
            h.assertTrue(f.view().seconds() == 0, "completed HUD");
            f.use(ItemStack.EMPTY);
            f.washed(player.getMainHandItem());
            f.stage(0);
            f.remove(0, 0);
            f.start();
            var tag = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
            tag.getCompound("vat").putInt("revision", 1);
            tag.getCompound("vat").putInt("elapsed", 299);
            level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), tag, level.registryAccess()));
        });
        h.runAtTickTime(330, () -> {
            f.stage(4);
            f.remove(0, 3);
            f.start();
            var future = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
            future.getCompound("vat").putInt("revision", 3);
            level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), future, level.registryAccess()));
            f.use(new ItemStack(Items.WATER_BUCKET));
            h.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "unknown revision consumed input");
            h.assertTrue(!player.gameMode.destroyBlock(pos) && level.getBlockEntity(pos) != null, "unknown batch mined");
            h.assertTrue(f.view().equals(VatView.INVALID), "locked HUD");
            var preserved = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
            h.assertTrue(preserved.getCompound("vat").equals(future.getCompound("vat")), "unknown revision overwritten");
            f.remove(0, 0);
            com.mojang.logging.LogUtils.getLogger().info("XP_VAT_OK");
            h.succeed();
        });
    }
}
