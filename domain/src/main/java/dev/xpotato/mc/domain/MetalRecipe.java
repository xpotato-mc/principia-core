package dev.xpotato.mc.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/** One input item of one metal, two packed output streams. All quantities in integer MU. */
public record MetalRecipe(String id, int revision, String machine, int tier, String metal,
                          String input, int inputMu, String product, int productMu, int productSize,
                          String scrap, int scrapMu, int scrapSize, int lossMu) {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public MetalRecipe {
        for (String key : new String[]{id, machine, metal, input, product, scrap}) {
            if (key.length() > 128 || !ID.matcher(key).matches())
                throw new IllegalArgumentException("Invalid identifier: " + key);
        }
        if (revision < 1 || tier < 1 || productSize <= 0 || scrapSize <= 0
                || productMu <= 0 || scrapMu < 0 || lossMu < 0
                || (long) productMu + scrapMu + lossMu != inputMu)
            throw new IllegalArgumentException("Invalid conditions or MU balance: " + id);
    }

    // Include the whole definition so a forgotten revision bump cannot reinterpret saved MU.
    public String key() {
        return String.join("|", "mu1", id, Integer.toString(revision), machine, Integer.toString(tier),
                metal, input, Integer.toString(inputMu), product, Integer.toString(productMu),
                Integer.toString(productSize), scrap, Integer.toString(scrapMu),
                Integer.toString(scrapSize), Integer.toString(lossMu));
    }

    public record Carry(String key, int product, int scrap) {
        public static final Carry EMPTY = new Carry("", 0, 0);
        public Carry {
            Objects.requireNonNull(key);
            if (product < 0 || scrap < 0 || key.isEmpty() != (product == 0 && scrap == 0))
                throw new IllegalArgumentException("Invalid carry");
        }
    }

    public sealed interface Result permits Plan, Stop {}
    public enum Stop implements Result {
        UNAVAILABLE, NO_RECIPE, WRONG_LAYOUT, WRONG_MACHINE, WRONG_INPUT, SHORT_INPUT, INCOMPATIBLE_CARRY, PRODUCT_FULL, SCRAP_FULL
    }
    public record Plan(int consume, int products, int scraps, long lossMu, Carry next) implements Result {}

    /** Pure preflight. Inputs are item counts, free space is measured in complete items. */
    public Result plan(String equipment, int grade, String spec, int available, int count,
                       int productFree, int scrapFree, Carry carry) {
        if (!machine.equals(equipment) || grade < tier) return Stop.WRONG_MACHINE;
        if (!input.equals(spec)) return Stop.WRONG_INPUT;
        if (count <= 0 || count > available) return Stop.SHORT_INPUT;
        if (!carry.equals(Carry.EMPTY) && (!key().equals(carry.key())
                || carry.product() >= productSize || carry.scrap() >= scrapSize))
            return Stop.INCOMPATIBLE_CARRY;

        // Each factor is at most Integer.MAX_VALUE, so the product plus a remainder fits a long.
        long a = (long) productMu * count + carry.product();
        long b = (long) scrapMu * count + carry.scrap();
        if (a / productSize > productFree) return Stop.PRODUCT_FULL;
        if (b / scrapSize > scrapFree) return Stop.SCRAP_FULL;
        int ar = (int) (a % productSize);
        int br = (int) (b % scrapSize);
        Carry next = ar == 0 && br == 0 ? Carry.EMPTY : new Carry(key(), ar, br);
        return new Plan(count, (int) (a / productSize), (int) (b / scrapSize), (long) lossMu * count, next);
    }
}
