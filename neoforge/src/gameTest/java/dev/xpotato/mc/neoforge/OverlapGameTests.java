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
        for (String id:List.of("duplicate","mixed","deep","tagged","rich")) {
            var feature=features.get(ResourceLocation.parse("ore_fixture:"+id));
            h.assertTrue(feature!=null && plains.hasFeature(feature)!=id.equals("duplicate"),"unexpected placement "+id);
        }
        String own="xpotato_core:tin_base",other="ore_fixture:same";
        var blocks=Set.of(Ores.PILOT.getFirst().stone().get());
        var a=new OreOverlap.Target(own,blocks,"height",100,6);
        var b=new OreOverlap.Target(other,blocks,"height",100,6);
        var both=Map.of(own,a,other,b);
        var policy=new OreOverlap();
        Set<String> none=Set.of(), explicit=Set.of(other);
        h.assertTrue(policy.resolve("tin",both,CORE_FIRST,none,explicit,none).isEmpty(),"protected");
        h.assertTrue(policy.resolve("tin",both,EXTERNAL_FIRST,none,none,none).contains(own),"external");
        h.assertTrue(policy.resolve("tin",Map.of(own,a),EXTERNAL_FIRST,none,none,none).isEmpty(),"fallback");
        h.assertTrue(policy.resolve("tin",Map.of(other,b),CORE_FIRST,explicit,none,none).isEmpty(),"no core here");
        h.assertTrue(policy.resolve("tin",both,COEXIST,none,none,none).isEmpty(),"coexist");
        h.assertTrue(policy.resolve("tin",both,DISABLE_CORE,none,none,none).contains(own),"disable");
        var distant=new OreOverlap.Target(other,blocks,"different",100,6);
        h.assertTrue(policy.resolve("tin",Map.of(own,a,other,distant),CORE_FIRST,explicit,none,none).equals(explicit),"manual");
        for (var higher:List.of(new OreOverlap.Target(other,blocks,"height",200,6),
                new OreOverlap.Target(other,blocks,"height",100,8),new OreOverlap.Target(other,blocks,"height",-1,6))) {
            h.assertTrue(policy.resolve("tin",Map.of(own,a,other,higher),CORE_FIRST,none,none,none).isEmpty(),"preserve higher or unknown supply");
        }
        var random=net.minecraft.util.RandomSource.create(73);
        h.assertTrue(OreAttempts.scaled(1,100,random)==1 && OreAttempts.scaled(2,400,random)==8,"rate bounds");
        h.assertTrue(random.nextInt()==net.minecraft.util.RandomSource.create(73).nextInt(),"default RNG sequence");
        int total=0;
        for(int i=0;i<10000;i++) total+=OreAttempts.scaled(1,150,random);
        h.assertTrue(Math.abs(total-15000)<250,"fractional rate");
        var lead=features.get(ResourceLocation.parse("xpotato_core:lead_base"));
        var rate=(OreAttempts)lead.placement().getFirst();
        int expected=Integer.parseInt(System.getenv().getOrDefault("PRINCIPIA_TEST_LEAD_PERCENT","100"));
        h.assertTrue(rate.resource.equals("lead") && rate.percent()==expected,"lead config "+rate.percent());
        h.assertTrue(OreOverlap.percent("tin").getAsInt()==100,"isolated per resource");
        if (expected==200) h.assertTrue(rate.count(random,net.minecraft.core.BlockPos.ZERO)==2,"double lead attempts");
        com.mojang.logging.LogUtils.getLogger().info("XP_OVERLAP_OK");
        h.succeed();
    }
}
