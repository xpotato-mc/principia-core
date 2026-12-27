package dev.xpotato.mc.vitalis;

import dev.xpotato.mc.domain.Atmosphere;
import dev.xpotato.mc.materials.FoodPortion;

/** Pure balance prototype, no player hooks. All limits are game tuning parameters. */
public record Exposure(double heatJ, double waterKg, double wetness, double mealJ) {
    public static final Exposure RESTED = new Exposure(0, 2, 0, 0);

    public Exposure {
        if (!(Math.abs(heatJ)<=100_000 && waterKg>=0 && waterKg<=2 && wetness>=0
                && wetness<=1 && mealJ>=0 && mealJ<=30_000))
            throw new IllegalArgumentException("Invalid exposure");
    }

    /** Apply once after successful consumption. A food's serving temperature is optional. */
    public Exposure eat(FoodPortion food, double directHeatJ) {
        if (!Double.isFinite(directHeatJ)) throw new IllegalArgumentException("Invalid serving heat");
        return new Exposure(Math.clamp(heatJ+directHeatJ,-100000,100000),
                Math.min(2,waterKg+food.waterKg()), wetness, Math.min(30000,mealJ+.05*food.energyJ()));
    }

    /** One loaded second. Caller supplies actual immersion and water temperature independently. */
    public Exposure step(Atmosphere air, double immersed, double waterK, boolean rain,
                         double activity, double radiantW) {
        if (!(immersed>=0 && immersed<=1 && waterK>0 && Double.isFinite(waterK)
                && activity>=0 && activity<=1 && Double.isFinite(radiantW)))
            throw new IllegalArgumentException("Invalid environment");
        double exposed=1-immersed;
        double wind=Math.min(16,air.horizontalSpeedMps());
        double wet=Math.max(wetness, rain ? 1 : immersed);
        double convection=(air.kelvin()-295.15)*(6+wind)*(1+wet)*exposed
                + (waterK-303.15)*40*immersed;
        double release=Math.min(20,mealJ);
        double net=convection+release+activity*75+radiantW-heatJ*.005;
        double sweat=Math.clamp(net,0,500)*.000002*exposed;
        double evaporated=(1-air.relativeHumidity())*exposed*Math.min(1,.4+wind*.1);
        double loss=.0001+activity*.0002+sweat+(heatJ < -20000 ? .00005 : 0);
        double cooling=(sweat*200000+wet*40)*evaporated;
        return new Exposure(Math.clamp(heatJ+net-cooling,-100000,100000),Math.max(0,waterKg-loss),
                Math.clamp(wet+sweat*50-.02*evaporated,0,1),mealJ-release);
    }
}
