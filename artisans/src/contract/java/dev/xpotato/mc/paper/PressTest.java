package dev.xpotato.mc.paper;

import dev.xpotato.mc.ferment.Batch.Item;
import dev.xpotato.mc.ferment.Batch.Recipe;
import java.util.EnumMap;
import java.util.Map;

import static dev.xpotato.mc.paper.PressBatch.*;

public final class PressTest {
    private static void require(boolean value) {
        if (!value) throw new AssertionError();
    }

    private static void verify(Input input, Item raw, Recipe recipe, int first, int second) {
        require(recipe.inputs().equals(Map.of(raw, input.cost)));
        require(recipe.ticks() == 0);
        require(EMPTY.start(input, input.cost - 1) == EMPTY);
        require(EMPTY.start(input, 64) == EMPTY.start(input, input.cost));
        var batch = EMPTY.start(input, input.cost);
        require(batch.id == first && batch.rest.id == second && batch.rest.rest == EMPTY);
        var products = new EnumMap<Item, Integer>(Item.class);
        for (int i = 0; i < 2; i++) {
            // Save and reopen, then attempt to start another job before collecting.
            batch = read(batch.id);
            for (var other : Input.values()) require(batch.start(other, 64) == batch);
            products.merge(Item.valueOf(batch.product.name()), batch.count, Integer::sum);
            batch = batch.rest;
        }
        require(batch == EMPTY && products.equals(recipe.outputs()));
    }

    public static void main(String[] args) {
        WritingTest.check();
        for (int n=0;n<=64;n++) {
            var run=MillRun.load(n);
            int total=Math.min(4,n/3);
            require(run.loads()==total);
            for(int i=0;i<=total*5;i++) {
                run=new MillRun(run.loads(),run.strokes());
                require(run.advance(false)==run);
                require(run.paddy()==3*(total-i/5) && run.rice()==2*(i/5) && run.bran()==i/5);
                require(run.pending()==(i<total*5));
                run=run.advance(true);
            }
            require(run.advance(true)==run);
        }
        require(Recipe.MILL.inputs().equals(Map.of(Item.PADDY,3)));
        require(Recipe.MILL.outputs().equals(Map.of(Item.WHITE_RICE,2,Item.BRAN_AND_HUSKS,1)));
        for (var batch : PressBatch.values()) require(read(batch.id) == batch);
        require(EMPTY.id == 0 && EMPTY.start(null, 64) == EMPTY);
        verify(Input.CANE, Item.CANE, Recipe.PRESS, 1, 2);
        verify(Input.JUICE, Item.JUICE, Recipe.SEPARATE, 3, 4);
        require(PRESSED.product == Product.JUICE && read(2).product == Product.BAGASSE);
        require(SEPARATED.product == Product.SUGAR && read(4).product == Product.MOLASSES);
        System.out.println("Artisans press contracts passed");
    }
}
