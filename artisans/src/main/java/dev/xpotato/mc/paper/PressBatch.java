package dev.xpotato.mc.paper;

/** Immediate processing. Only uncollected products need a persistent block state. */
enum PressBatch {
    EMPTY(0, null, 0, null),
    FIBRE(2, Product.BAGASSE, 1, EMPTY),
    PRESSED(1, Product.JUICE, 1, FIBRE),
    SYRUP(4, Product.MOLASSES, 1, EMPTY),
    SEPARATED(3, Product.SUGAR, 2, SYRUP);

    enum Product { JUICE, BAGASSE, SUGAR, MOLASSES }
    enum Input {
        CANE(3, PRESSED), JUICE(1, SEPARATED);
        final int cost;
        final PressBatch result;

        Input(int cost, PressBatch result) {
            this.cost = cost;
            this.result = result;
        }
    }

    // Saved values are stable, independent of enum order.
    final int id;
    final Product product;
    final int count;
    final PressBatch rest;

    PressBatch(int id, Product product, int count, PressBatch rest) {
        this.id = id;
        this.product = product;
        this.count = count;
        this.rest = rest;
    }

    static PressBatch read(int id) {
        return switch (id) {
            case 0 -> EMPTY;
            case 1 -> PRESSED;
            case 2 -> FIBRE;
            case 3 -> SEPARATED;
            case 4 -> SYRUP;
            default -> throw new IllegalArgumentException("Unknown press state " + id);
        };
    }

    PressBatch start(Input input, int count) {
        return this == EMPTY && input != null && count >= input.cost ? input.result : this;
    }
}
