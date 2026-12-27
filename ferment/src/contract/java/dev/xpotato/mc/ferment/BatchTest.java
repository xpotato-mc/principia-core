package dev.xpotato.mc.ferment;

import java.util.Map;
import static dev.xpotato.mc.ferment.Batch.Item.*;
import static dev.xpotato.mc.ferment.Batch.Phase.*;
import static dev.xpotato.mc.ferment.Batch.Recipe.*;

public final class BatchTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    private static void cane() {
        var machine = new Batch();
        machine.deposit(CANE, 3);
        check(machine.reserve(PRESS) && machine.phase() == READY);
        check(machine.take(JUICE, 1) == 1 && !machine.reserve(PRESS));
        check(machine.take(JUICE, 1) == 0);
        check(machine.take(BAGASSE, 1) == 1 && machine.phase() == IDLE);
        machine.deposit(BAGASSE, 1);
        check(machine.reserve(PULP) && machine.take(PAPER, 64) == 1);
        machine.deposit(JUICE, 1);
        check(machine.reserve(SEPARATE));
        check(machine.take(SUGAR, 1) == 1 && machine.take(SUGAR, 64) == 1);
        check(machine.take(MOLASSES, 1) == 1);
        check(!machine.reserve(CONCENTRATE));
        machine.deposit(JUICE, 1);
        check(machine.reserve(CONCENTRATE));
        check(machine.take(BLACK_SUGAR, 64) == 3 && machine.take(MOLASSES, 64) == 0);
        check(!machine.reserve(SEPARATE));
    }

    private static void molasses() {
        var machine = new Batch();
        machine.deposit(MOLASSES, 2);
        machine.deposit(WATER, 1);
        check(!machine.reserve(FERMENT_MOLASSES));
        check(machine.count(MOLASSES) == 2 && machine.count(WATER) == 1);
        machine.deposit(YEAST, 1);
        check(machine.reserve(FERMENT_MOLASSES) && !machine.reserve(FERMENT_MOLASSES));
        check(machine.count(MOLASSES) == 1 && machine.count(WATER) == 0 && machine.count(YEAST) == 0);
        check(machine.tick(true));
        machine.pause(true);
        check(machine.phase() == PAUSED && !machine.tick(true));
        machine.pause(false);
        for (int i = 0; i < 3000; i++) check(!machine.tick(false));
        check(machine.elapsed() == 1);
        for (int i = 1; i < 1199; i++) check(machine.tick(true));
        check(machine.take(BASE, 1) == 0 && machine.phase() == PROCESSING);
        check(machine.tick(true) && machine.phase() == READY && !machine.tick(true));
        check(machine.take(BASE, 0) == 0 && machine.phase() == READY);
        check(machine.take(BASE, 1) == 1 && machine.take(BASE, 1) == 0);
        check(machine.dismantle().equals(Map.of(MOLASSES, 1)));
    }

    private static void rice() {
        var machine = new Batch();
        machine.deposit(PADDY, 9);
        for (int i = 0; i < 2; i++) {
            check(machine.reserve(MILL));
            check(machine.take(WHITE_RICE, 64) == 2 && machine.take(BRAN_AND_HUSKS, 64) == 1);
            machine.deposit(WHITE_RICE, 2);
        }
        check(machine.reserve(MAKE_KOJI) && machine.take(KOJI, 1) == 1);
        machine.deposit(KOJI, 1);
        machine.deposit(WATER, 1);
        machine.deposit(YEAST, 1);
        check(machine.reserve(BREW_SAKE));
        for (int i = 0; i < 2399; i++) check(machine.tick(true));
        check(machine.phase() == PROCESSING && machine.tick(true));
        check(machine.take(SAKE, 1) == 1 && machine.take(SAKE, 1) == 0);
        check(machine.dismantle().equals(Map.of(PADDY, 3, WHITE_RICE, 1, LEES, 1)));
        check(machine.dismantle().isEmpty() && machine.take(LEES, 1) == 0);
        BREW_SAKE.inputs().forEach(machine::deposit);
        check(machine.reserve(BREW_SAKE) && machine.tick(true));
        machine.pause(true);
        check(machine.dismantle().equals(BREW_SAKE.inputs()));
        check(machine.dismantle().isEmpty() && !machine.tick(true));
    }

    private static void cask() {
        check(FERMENT_MOLASSES.inputs().equals(Map.of(MOLASSES,1,WATER,1,YEAST,1)));
        var b = new Batch();
        FERMENT_MOLASSES.inputs().forEach(b::deposit);
        check(b.reserve(FERMENT_MOLASSES));
        check(CaskCycle.step(0,true)==0);
        int stage=1;
        for (; stage < CaskCycle.READY; stage=CaskCycle.step(stage,true)) {
            check(CaskCycle.step(stage,false)==stage);
            check(b.phase()==PROCESSING);
            check(Batch.restore(b.snapshot()).dismantle().equals(FERMENT_MOLASSES.inputs()));
            for (int i=0; i<CaskCycle.INTERVAL; i++) check(b.tick(true));
        }
        check(b.phase()==READY && CaskCycle.step(stage,true)==stage);
        check(b.dismantle().equals(Map.of(BASE,1)));
    }

    public static void main(String[] args) {
        cask();
        var b = new Batch();
        FERMENT_MOLASSES.inputs().forEach(b::deposit);
        check(b.reserve(FERMENT_MOLASSES) && b.tick(true));
        b.pause(true);
        var paused = Batch.restore(b.snapshot());
        check(paused.phase() == PAUSED && paused.elapsed() == 1 && !paused.tick(true));
        check(paused.dismantle().equals(FERMENT_MOLASSES.inputs()));
        var split = new Batch();
        split.deposit(JUICE, 1);
        check(split.reserve(SEPARATE) && split.take(SUGAR, 1) == 1);
        var loaded = Batch.restore(split.snapshot());
        check(loaded.dismantle().equals(Map.of(SUGAR, 1, MOLASSES, 1)));
        check(Batch.restore(loaded.snapshot()).dismantle().isEmpty());
        try {
            new Batch.Snapshot(1, SEPARATE, 0, false, Map.of(), Map.of(SUGAR, 3));
            throw new AssertionError();
        } catch (IllegalArgumentException expected) {}
        try {
            new Batch.Snapshot(1, BREW_SAKE, 1, false, Map.of(LEES, Integer.MAX_VALUE), Map.of());
            throw new AssertionError();
        } catch (ArithmeticException expected) {}
        cane();
        molasses();
        rice();
        System.out.println("Ferment contract OK");
    }
}
