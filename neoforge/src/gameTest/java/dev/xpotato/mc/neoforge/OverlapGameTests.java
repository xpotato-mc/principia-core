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
        for (String id:List.of("duplicate","mixed","deep","tagged","rich","lead_a","lead_b","phosphorus")) {
            var feature=features.get(ResourceLocation.parse("ore_fixture:"+id));
            h.assertTrue(feature!=null && plains.hasFeature(feature)==id.equals("mixed"),"unexpected placement "+id);
        }
        String own="xpotato_core:tin_base",other="ore_fixture:same";
        var blocks=Set.of(Ores.ALL.getFirst().stone().get());
        var a=new OreOverlap.Target(own,blocks);
        var b=new OreOverlap.Target(other,blocks);
        var both=Map.of(own,a,other,b);
        var policy=new OreOverlap();
        Set<String> none=Set.of(), explicit=Set.of(other);
        h.assertTrue(policy.resolve("tin",both,100,CORE_FIRST,none,explicit,none).isEmpty(),"protected");
        h.assertTrue(policy.resolve("tin",both,100,EXTERNAL_FIRST,none,none,none).contains(own),"external");
        h.assertTrue(policy.resolve("tin",Map.of(own,a),100,EXTERNAL_FIRST,none,none,none).isEmpty(),"fallback");
        h.assertTrue(policy.resolve("tin",Map.of(other,b),100,CORE_FIRST,explicit,none,none).isEmpty(),"no core here");
        h.assertTrue(policy.resolve("tin",both,100,COEXIST,none,none,none).isEmpty(),"coexist");
        h.assertTrue(policy.resolve("tin",both,100,DISABLE_CORE,none,none,none).contains(own),"disable");
        var distant=new OreOverlap.Target(other,blocks);
        h.assertTrue(policy.resolve("tin",Map.of(own,a,other,distant),100,CORE_FIRST,explicit,none,none).equals(explicit),"manual");
        var zero=policy.resolve("tin",both,0,COEXIST,none,explicit,none);
        h.assertTrue(zero.containsAll(Set.of(own,other)),"zero takes precedence");
        var alias=new OreOverlap.Target(other,Set.of(net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK));
        h.assertTrue(policy.resolve("tin",Map.of(own,a,other,alias),100,CORE_FIRST,none,none,none).isEmpty(),"untagged");
        h.assertTrue(policy.resolve("tin",Map.of(own,a,other,alias),100,CORE_FIRST,none,none,
                Set.of("minecraft:amethyst_block")).equals(explicit),"explicit alias");
        h.assertTrue(OreWarnings.risky("phosphate",0) && !OreWarnings.risky("phosphate",100),"foreign zero warning");
        h.assertTrue(OreWarnings.registered("phosphate","principia_weather:calendar"),"raw item evidence");
        h.assertTrue(!OreWarnings.risky("unregistered",0),"no evidence");
        var random=net.minecraft.util.RandomSource.create(73);
        h.assertTrue(OreAttempts.scaled(1,100,random)==1 && OreAttempts.scaled(2,400,random)==8,"rate bounds");
        h.assertTrue(random.nextInt()==net.minecraft.util.RandomSource.create(73).nextInt(),"default RNG sequence");
        h.assertTrue(OreAttempts.scaled(2,0,random)==0,"zero placements");
        int total=0;
        for(int i=0;i<10000;i++) total+=OreAttempts.scaled(1,150,random);
        h.assertTrue(Math.abs(total-15000)<250,"fractional rate");
        var lead=features.get(ResourceLocation.parse("xpotato_core:lead_base"));
        var rate=(OreAttempts)lead.placement().getFirst();
        int expected=Integer.parseInt(System.getenv().getOrDefault("PRINCIPIA_TEST_LEAD_PERCENT","100"));
        h.assertTrue(rate.resource.equals("lead") && rate.percent()==expected,"lead config "+rate.percent());
        h.assertTrue(OreOverlap.percent("tin").getAsInt()==100,"isolated per resource");
        if (expected==200) h.assertTrue(rate.attempts(0L,random,net.minecraft.core.BlockPos.ZERO)==2,"double lead attempts");
        com.mojang.logging.LogUtils.getLogger().info("XP_OVERLAP_OK");
        h.succeed();
    }
}
