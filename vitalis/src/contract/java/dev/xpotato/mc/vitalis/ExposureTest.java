package dev.xpotato.mc.vitalis;

import dev.xpotato.mc.domain.Atmosphere;
import dev.xpotato.mc.materials.FoodPortion;

public final class ExposureTest {
    static void check(boolean condition) { if (!condition) throw new AssertionError(); }
    static Atmosphere air(double rh) { return new Atmosphere(1,295.15,101325,rh,4,0,0); }
    public static void main(String[] args) {
        var start=Exposure.RESTED;
        var dry=start.step(air(.1),0,280,false,0,0);
        var rain=start.step(air(.1),0,280,true,0,0);
        var river=start.step(air(.1),1,280,false,0,0);
        check(dry.heatJ()==0 && rain.waterKg()==dry.waterKg() && rain.heatJ()<dry.heatJ());
        check(river.heatJ()<rain.heatJ() && river.wetness()==1);
        check(river.equals(start.step(air(.95),1,280,false,0,0)));
        var humid=start.step(air(.9),0,280,false,1,200);
        var arid=start.step(air(.1),0,280,false,1,200);
        check(humid.waterKg()==arid.waterKg() && humid.heatJ()>arid.heatJ());
        var carrot=FoodPortion.rawCarrot(.1);
        var empty=new Exposure(0,0,0,0);
        var hot=empty.eat(carrot,100);
        var cold=empty.eat(carrot,-100);
        check(hot.mealJ()==cold.mealJ() && hot.heatJ()>cold.heatJ() && hot.waterKg()==carrot.waterKg());
        for (int n=0;n<500;n++) hot=hot.step(air(.5),0,280,false,0,0);
        check(hot.mealJ()==0);
        System.out.println("Vitalis exposure balance passed");
    }
}
