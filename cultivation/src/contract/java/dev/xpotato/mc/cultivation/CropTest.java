package dev.xpotato.mc.cultivation;

import static dev.xpotato.mc.cultivation.Crop.*;
import static dev.xpotato.mc.cultivation.Crop.Effect.*;
import static dev.xpotato.mc.cultivation.Crop.Event.*;
import static dev.xpotato.mc.cultivation.Crop.Seed.*;
import static dev.xpotato.mc.cultivation.Crop.Site.*;
import static dev.xpotato.mc.cultivation.Crop.Stage.*;

public final class CropTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void terminal(Crop crop, Site site, Event event, Effect expected) {
        check(crop.apply(site, event) == expected);
        check(crop.stage() == REMOVED && crop.progress() == 0);
        for (Event again : Event.values())
            for (Site s : Site.values()) check(crop.apply(s, again) == NONE);
    }

    private static Crop copy(Crop crop) { return restore(crop.stage(), crop.progress()); }

    private static void paused(Crop crop, Site site, Event event) {
        Stage before = crop.stage();
        int count = crop.progress();
        check(crop.apply(site, event) == NONE && crop.stage() == before && crop.progress() == count);
    }

    private static void cycle(Seed seed, Site site, Stage[] stages, int steps) {
        Crop crop = plant(seed, site, true).orElseThrow();
        boolean cane = seed == BUD_CUTTING;
        for (Stage stage : stages) {
            for (int i = 0; i < steps; i++) {
                check(crop.stage() == stage && crop.progress() == i);
                crop = copy(crop);
                paused(crop, UNKNOWN, RECHECK);
                paused(crop, UNKNOWN, GROWTH_SUCCESS);
                paused(crop, PAUSED, GROWTH_SUCCESS);
                paused(crop, site, RECHECK);
                if (!cane) paused(crop, DRY_PADDY, GROWTH_SUCCESS);
                Effect refund = cane ? DROP_ONE_CUTTING : DROP_ONE_PADDY;
                terminal(copy(crop), site, BREAK, refund);
                terminal(copy(crop), UNKNOWN, BREAK, refund);
                terminal(copy(crop), INVALID, RECHECK, refund);
                terminal(copy(crop), cane ? WET_PADDY : CANE_GROUND, GROWTH_SUCCESS, refund);
                if (stage == ROOTED && i == steps - 1) {
                    terminal(crop, site, GROWTH_SUCCESS, REPLACE_WITH_VANILLA_CANE_AGE_0);
                    return;
                }
                check(crop.apply(site, GROWTH_SUCCESS) == NONE);
            }
        }
        check(crop.stage() == RIPE && crop.progress() == 0);
        paused(crop, WET_PADDY, GROWTH_SUCCESS);
        terminal(copy(crop), DRY_PADDY, BREAK, DROP_THREE_PADDY);
        terminal(copy(crop), UNKNOWN, BREAK, DROP_THREE_PADDY);
        terminal(copy(crop), INVALID, RECHECK, DROP_THREE_PADDY);
        terminal(crop, WET_PADDY, BREAK, DROP_THREE_PADDY);
    }

    public static void main(String[] args) {
        check(cuttingsFromCane(1) == 2 && cuttingsFromCane(0) == 0);
        try { cuttingsFromCane(-1); throw new AssertionError(); }
        catch (IllegalArgumentException expected) {}
        try { cuttingsFromCane(Integer.MAX_VALUE); throw new AssertionError(); }
        catch (ArithmeticException expected) {}
        for (Site site : Site.values()) {
            for (Seed seed : Seed.values()) {
                check(plant(seed, site, false).isEmpty());
                check(plant(seed, site, true).isPresent() == (seed == BUD_CUTTING ? site == CANE_GROUND : site == WET_PADDY));
            }
        }
        for (Stage stage : Stage.values()) {
            int limit = switch (stage) {
                case PLANTED, ROOTED -> 8;
                case SEEDLING, TILLERING, HEADING -> 4;
                case RIPE, REMOVED -> 1;
            };
            for (int bad : new int[]{-1, limit}) {
                try { restore(stage, bad); throw new AssertionError(); }
                catch (IllegalArgumentException expected) {}
            }
        }
        cycle(BUD_CUTTING, CANE_GROUND, new Stage[]{PLANTED, ROOTED}, 8);
        cycle(PADDY, WET_PADDY, new Stage[]{SEEDLING, TILLERING, HEADING}, 4);
        for (boolean fertilized : new boolean[]{false,true}) {
            Crop rice=plant(PADDY,WET_PADDY,true).orElseThrow();
            int ticks=fertilized ? 10 : 12;
            for (int t=0;t<ticks;t++) {
                paused(rice, DRY_PADDY, GROWTH_SUCCESS);
                rice=copy(rice);
                check(rice.growIrrigatedRice(fertilized)==(t==0 && fertilized ? 3 : 1));
            }
            check(rice.stage()==RIPE);
            terminal(rice,WET_PADDY,BREAK,DROP_THREE_PADDY);
        }
        System.out.println("Cultivation contract OK: cane 16, rice 12 or 10 with compost, single terminal effect");
    }
}
