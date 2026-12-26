package dev.xpotato.mc;

import dev.xpotato.mc.domain.MetalRecipe;
import dev.xpotato.mc.domain.MetalRecipe.*;
import static dev.xpotato.mc.ContractTest.expect;

final class YieldTest {
    static MetalRecipe recipe(int revision, int unit, int plate, int scrap, int loss) {
        return new MetalRecipe("test:roll", revision, "test:roller", 1, "mat:copper", "mat:cu_standard",
                unit, "test:cu_plate", plate, unit, "test:cu_scrap", scrap, 18, loss);
    }

    static Plan batch(MetalRecipe r, int n, Carry c) {
        return (Plan) r.plan(r.machine(), 1, r.input(), n, n, Integer.MAX_VALUE, Integer.MAX_VALUE, c);
    }

    static void compare(MetalRecipe r, int n) {
        var whole = batch(r, n, Carry.EMPTY);
        long main = 0, scrap = 0, loss = 0;
        var c = Carry.EMPTY;
        for (int i = 1; i <= n; i++) {
            var p = batch(r, 1, c);
            main += p.products();
            scrap += p.scraps();
            loss += p.lossMu();
            c = p.next();
            expect((long) i * r.inputMu() == main * r.productSize() + scrap * r.scrapSize()
                    + loss + c.product() + c.scrap());
        }
        expect(whole.products() == main && whole.scraps() == scrap
                && whole.lossMu() == loss && whole.next().equals(c));
    }

    static void run() {
        var copper = recipe(1, 144, 108, 18, 18);
        compare(copper, 1001);
        var first = batch(copper, 1, Carry.EMPTY);
        expect(first.products() == 0 && first.next().product() == 108 && first.scraps() == 1);
        expect(batch(copper, 4, Carry.EMPTY).equals(new Plan(4, 3, 4, 72, Carry.EMPTY)));
        // Synthetic 10-MU unit: 9 MU product per operation, 1 MU lost.
        var ninety = recipe(1, 10, 9, 0, 1);
        compare(ninety, 10);
        expect(batch(ninety, 10, Carry.EMPTY).equals(new Plan(10, 9, 0, 10, Carry.EMPTY)));
        compare(recipe(1, 144, 111, 17, 16), 1001);
        expect(batch(copper, Integer.MAX_VALUE, Carry.EMPTY).lossMu() == 18L * Integer.MAX_VALUE);
        for (var changed : new MetalRecipe[]{recipe(2, 144, 108, 18, 18), recipe(1, 144, 109, 18, 17)}) {
            expect(changed.plan(changed.machine(), 1, changed.input(), 1, 1, 9, 9, first.next())
                    == Stop.INCOMPATIBLE_CARRY);
        }
        expect(copper.plan(copper.machine(), 0, copper.input(), 1, 1, 1, 1, Carry.EMPTY) == Stop.WRONG_MACHINE);
        expect(copper.plan(copper.machine(), 1, copper.input(), 1, 2, 1, 1, Carry.EMPTY) == Stop.SHORT_INPUT);
        expect(copper.plan(copper.machine(), 1, "mat:other", 1, 1, 1, 1, Carry.EMPTY) == Stop.WRONG_INPUT);
        try {
            recipe(1, 144, 109, 18, 18);
            throw new AssertionError("accepted mass gain");
        } catch (IllegalArgumentException expected) { }
        System.out.println("Yield and conservation checks passed");
    }
}
