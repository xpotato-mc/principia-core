package dev.xpotato.mc.neoforge;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.gametest.*;
import static dev.xpotato.mc.neoforge.OreOverlap.Mode.*;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class OverlapGameTests {
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void duplicateOres(GameTestHelper h) {
        var access=h.getLevel().registryAccess();
        var features=access.registryOrThrow(Registries.PLACED_FEATURE);
        var plains=access.registryOrThrow(Registries.BIOME).get(Biomes.PLAINS).getGenerationSettings();
        for (String id:List.of("duplicate","mixed","deep","tagged")) {
            var feature=features.get(ResourceLocation.parse("ore_fixture:"+id));
            h.assertTrue(feature!=null && plains.hasFeature(feature)!=id.equals("duplicate"),"unexpected placement "+id);
        }
        String own="xpotato_core:tin_base",other="ore_fixture:same";
        var blocks=Set.of(Ores.PILOT.getFirst().stone().get());
        var a=new OreOverlap.Target(own,blocks,"height");
        var b=new OreOverlap.Target(other,blocks,"height");
        var both=Map.of(own,a,other,b);
        var policy=new OreOverlap();
        Set<String> none=Set.of(), explicit=Set.of(other);
        h.assertTrue(policy.resolve("tin",both,CORE_FIRST,none,explicit,none).isEmpty(),"protected");
        h.assertTrue(policy.resolve("tin",both,EXTERNAL_FIRST,none,none,none).contains(own),"external");
        h.assertTrue(policy.resolve("tin",Map.of(own,a),EXTERNAL_FIRST,none,none,none).isEmpty(),"fallback");
        h.assertTrue(policy.resolve("tin",Map.of(other,b),CORE_FIRST,explicit,none,none).isEmpty(),"no core here");
        h.assertTrue(policy.resolve("tin",both,COEXIST,none,none,none).isEmpty(),"coexist");
        h.assertTrue(policy.resolve("tin",both,DISABLE_CORE,none,none,none).contains(own),"disable");
        var distant=new OreOverlap.Target(other,blocks,"different");
        h.assertTrue(policy.resolve("tin",Map.of(own,a,other,distant),CORE_FIRST,explicit,none,none).equals(explicit),"manual");
        com.mojang.logging.LogUtils.getLogger().info("XP_OVERLAP_OK");
        h.succeed();
    }
}
