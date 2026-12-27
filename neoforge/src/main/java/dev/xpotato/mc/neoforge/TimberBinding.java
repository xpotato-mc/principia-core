package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.materials.Timber;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Tag membership only. A log item supplies neither a measured mass nor a kiln grade. */
public final class TimberBinding {
    private TimberBinding() {}
    private static final TagKey<Item> UBAME = TagKey.create(Registries.ITEM,
            ResourceLocation.parse("c:logs/ubame_oak"));

    public static Optional<Timber.Species> species(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(ItemTags.LOGS_THAT_BURN)) return Optional.empty();
        boolean oak=stack.is(ItemTags.OAK_LOGS);
        boolean ubame=stack.is(UBAME);
        if (oak && ubame) return Optional.empty();
        return Optional.of(ubame ? Timber.Species.UBAME_OAK : oak ? Timber.Species.OAK : Timber.Species.UNSPECIFIED);
    }
}
