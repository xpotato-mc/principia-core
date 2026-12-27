package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.weather.WeatherMod;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class WeatherGameTests {
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void regionalAtmosphere(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new net.minecraft.core.BlockPos(0,1,0));
        for (String id : java.util.List.of("thermo_hygrometer","anemometer","calendar")) {
            var key=net.minecraft.resources.ResourceLocation.parse("principia_weather:"+id);
            var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(key);
            h.assertTrue(item!=net.minecraft.world.item.Items.AIR && level.getRecipeManager().byKey(key).isPresent(),id);
            var tester=new net.neoforged.neoforge.common.util.FakePlayer(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"WeatherTest"));
            tester.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
            tester.setItemInHand(hand,item.getDefaultInstance());
            h.assertTrue(item.use(level,tester,hand).getResult().consumesAction() && tester.getCooldowns().isOnCooldown(item),"use "+id);
        }
        var date=WeatherMod.calendar(level).orElseThrow();
        h.assertTrue(date.gameTime()==level.getGameTime() && date.dayOfSeason()>=1 && date.dayOfSeason()<=24, "calendar");
        var low=WeatherMod.sample(level,pos).orElseThrow();
        h.assertTrue(low.equals(WeatherMod.sample(level,pos).orElseThrow()), "unstable sample");
        var high=WeatherMod.sample(level,pos.above(48)).orElseThrow();
        h.assertTrue(high.pressurePa()<low.pressurePa() && high.eastMps()==low.eastMps(), "altitude");
        h.assertTrue(low.airDensityKgPerM3()>0 && high.airDensityKgPerM3()>0, "density");
        var far=pos.offset(1000000,0,0);
        h.assertTrue(!level.hasChunkAt(far) && WeatherMod.sample(level,far).isEmpty()
                && !level.hasChunkAt(far), "unloaded chunk");
        h.assertTrue(WeatherMod.sample(level,pos.above(1024)).isEmpty(), "build height");
        var nether=level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        if (nether!=null) h.assertTrue(WeatherMod.sample(nether,pos).isEmpty(), "dimension");
        if (nether!=null) h.assertTrue(WeatherMod.calendar(nether).orElseThrow().equals(date), "shared date");
        com.mojang.logging.LogUtils.getLogger().info("XP_WEATHER_OK");
        h.succeed();
    }
}
