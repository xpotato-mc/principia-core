package dev.xpotato.mc.insight.client;

import dev.xpotato.mc.paper.client.ArtisansClient;
import dev.xpotato.mc.paper.Vat;
import dev.xpotato.mc.neoforge.MaterialComponents;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.network.chat.Component;

final class PaperBridge {
    static int inkScore(ItemStack stack) {
        return dev.xpotato.mc.paper.PaperMod.inkScore(stack);
    }

    static void connect(KeyMapping key) {
        ArtisansClient.connect(key, PrincipiaClient::browse);
        PrincipiaClient.register(() -> ArtisansClient.guide(true), PaperBridge::preview);
    }
    // Display only. Never registered with the crafting manager.
    private static PrincipiaClient.Process preview() {
        var recipe = Vat.V1;
        var paper = new ItemStack(Items.PAPER, recipe.produce());
        paper.set(MaterialComponents.SPEC.get(), recipe.output());
        var inputs = NonNullList.<Ingredient>create();
        inputs.add(Ingredient.of(Items.WATER_BUCKET));
        for (int i = 0; i < recipe.consume(); i++) inputs.add(Ingredient.of(Items.SUGAR_CANE));
        var preview = new ShapelessRecipe("", CraftingBookCategory.MISC, paper, inputs);
        return new PrincipiaClient.Process(new RecipeHolder<>(ResourceLocation.parse(recipe.id()), preview),
                Component.translatable("vat.xpotato_paper.process", recipe.duration() / 20), () -> ArtisansClient.guide(false));
    }

}
