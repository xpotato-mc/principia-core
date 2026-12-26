package dev.xpotato.mc.neoforge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Server light levels only. No assertions about brightness on screen. */
@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class LightingGameTests {
    @GameTest(templateNamespace="minecraft", template="xp_photometry", timeoutTicks=160)
    public static void stoneWall(GameTestHelper h) {
        var center = new BlockPos(2, 2, 2);
        var wall = center.east();
        var lamp = center.east(2);
        var level = h.getLevel();
        var probe = h.absolutePos(center);
        for (var direction : Direction.values()) h.setBlock(center.relative(direction), Blocks.STONE);
        h.setBlock(lamp, Blocks.GLOWSTONE);
        // Do not accept a zero from a light engine that never processed the source.
        class Probe {
            int phase;
            int stable;
            void sample() {
                int block = level.getBrightness(LightLayer.BLOCK, probe);
                int sky = level.getBrightness(LightLayer.SKY, probe);
                int source = level.getBrightness(LightLayer.BLOCK, h.absolutePos(lamp));
                int expected = phase == 1 ? 13 : 0;
                if (source != 15 || block != expected || (phase != 1 && sky != 0)) {
                    stable = 0;
                    return;
                }
                if (++stable < 5) return;
                com.mojang.logging.LogUtils.getLogger().info("XP_LIGHT phase=" + phase + " block=" + block + " sky=" + sky);
                stable = 0;
                if (phase == 2) {
                    com.mojang.logging.LogUtils.getLogger().info("XP_LIGHT_OK");
                    h.succeed();
                } else {
                    h.setBlock(wall, phase++ == 0 ? Blocks.AIR : Blocks.STONE);
                }
            }
        }
        h.onEachTick(new Probe()::sample);
    }
}
