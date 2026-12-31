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
        var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key.getNamespace().equals("strata")) {
            String path = key.getPath();
            if (path.startsWith("stripped_")) path = path.substring("stripped_".length());
            for (var tree : Timber.Species.values()) {
                if (tree == Timber.Species.UNSPECIFIED || tree == Timber.Species.OAK) continue;
                String species = tree.name().toLowerCase(java.util.Locale.ROOT);
                if (path.equals(species + "_log") || path.equals(species + "_wood")) {
                    if (oak || (ubame && tree != Timber.Species.UBAME_OAK)) return Optional.empty();
                    return Optional.of(tree);
                }
            }
        }
        if (oak && ubame) return Optional.empty();
        return Optional.of(ubame ? Timber.Species.UBAME_OAK : oak ? Timber.Species.OAK : Timber.Species.UNSPECIFIED);
    }
}
