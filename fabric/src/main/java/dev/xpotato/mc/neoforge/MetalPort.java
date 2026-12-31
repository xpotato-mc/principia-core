package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.domain.Binding;
import dev.xpotato.mc.domain.MetalRecipe;
import dev.xpotato.mc.domain.MetalRecipe.*;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Immediate operations on three dedicated slots of one machine. No automatic ticking. */
public abstract class MetalPort<T extends BlockEntity & Container> {
    private static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<net.minecraft.nbt.CompoundTag> DATA = net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(XpotatoCore.id("metal_data"), builder -> builder.initializer(net.minecraft.nbt.CompoundTag::new).persistent(net.minecraft.nbt.CompoundTag.CODEC));
    static final String FIELD = "xpotato_core:metal_carry";
    private final T owner;

    protected MetalPort(T owner) { this.owner = owner; }

    /** The adapter must validate metal, all three spec IDs and MU per item against its own forms. */
    protected abstract boolean accepts(MetalRecipe recipe);
    protected abstract String machine();
    protected abstract int tier();
    protected abstract ItemStack product();
    protected abstract ItemStack scrap();
    /** Owned storage in input, product, scrap order. No lazy loot or externally backed handlers. */
    protected abstract NonNullList<ItemStack> slots();

    private int free(ItemStack slot, ItemStack sample) {
        int max = Math.min(owner.getMaxStackSize(sample), sample.getMaxStackSize());
        if (slot.isEmpty()) return max;
        return ItemStack.isSameItemSameComponents(slot, sample) ? max - slot.getCount() : 0;
    }

    private static Carry read(CompoundTag root) {
        if (!root.contains(FIELD)) return Carry.EMPTY;
        var tag = root.getCompound(FIELD);
        if (tag.size() != 3 || !tag.contains("key", Tag.TAG_STRING) || tag.getString("key").isEmpty()
                || !tag.contains("product", Tag.TAG_INT) || !tag.contains("scrap", Tag.TAG_INT))
            throw new IllegalArgumentException("Invalid carry data");
        return new Carry(tag.getString("key"), tag.getInt("product"), tag.getInt("scrap"));
    }

    private static CompoundTag encode(Carry carry) {
        var tag = new CompoundTag();
        tag.putString("key", carry.key());
        tag.putInt("product", carry.product());
        tag.putInt("scrap", carry.scrap());
        return tag;
    }

    public final Result process(ResourceLocation id, int count) {
        if (!(owner.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !SingleBlockPort.active(level, owner)) return Stop.UNAVAILABLE;
        var recipe = MetalRecipes.find(level.getServer(), id).orElse(null);
        if (recipe == null) return Stop.NO_RECIPE;
        if (!accepts(recipe)) return Stop.WRONG_LAYOUT;
        var slots = slots();
        if (slots.size() < 3) return Stop.WRONG_LAYOUT;
        var input = slots.get(0);
        if (input.isEmpty()) return Stop.SHORT_INPUT;
        if (!(StackBinding.resolve(input) instanceof Binding.Exact exact)) return Stop.WRONG_INPUT;
        var main = product();
        var side = scrap();
        if (main.isEmpty() || side.isEmpty()) return Stop.WRONG_LAYOUT;
        var root = owner.getAttachedOrCreate(DATA);
        Carry carry;
        try { carry = read(root); }
        catch (IllegalArgumentException invalid) { return Stop.INCOMPATIBLE_CARRY; }
        var result = recipe.plan(machine(), tier(), exact.spec(), input.getCount(), count,
                free(slots.get(1), main), free(slots.get(2), side), carry);
        if (!(result instanceof Plan plan)) return result;

        var remaining = input.copyWithCount(input.getCount() - plan.consume());
        var plates = plan.products() == 0 ? slots.get(1) : main.copyWithCount(slots.get(1).getCount() + plan.products());
        var scraps = plan.scraps() == 0 ? slots.get(2) : side.copyWithCount(slots.get(2).getCount() + plan.scraps());
        var pending = plan.next().equals(Carry.EMPTY) ? null : encode(plan.next());

        // Single server-thread publication. No callbacks until all slots and carry agree.
        slots.set(0, remaining);
        slots.set(1, plates);
        slots.set(2, scraps);
        if (pending == null) root.remove(FIELD);
        else root.put(FIELD, pending);
        owner.setChanged();
        return plan;
    }
}
