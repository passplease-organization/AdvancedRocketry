package passplease.advancedRocketry.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeInput;

public record MachineMaterial(Ingredient ingredient, int count) {
    public MachineMaterial {
        if (ingredient.isEmpty() || count < 1 || count > 64) throw new IllegalArgumentException("Invalid machine input");
    }
    static final Codec<MachineMaterial> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(MachineMaterial::ingredient),
            Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(MachineMaterial::count)
    ).apply(instance, MachineMaterial::new));
    static final StreamCodec<RegistryFriendlyByteBuf, MachineMaterial> STREAM = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, MachineMaterial::ingredient, ByteBufCodecs.VAR_INT, MachineMaterial::count, MachineMaterial::new);

    /** Assign each material a distinct slot. Backtrack when ingredient tags overlap. */
    static int[] costs(List<MachineMaterial> ingredients, RecipeInput input, int slots) {
        int[] counts = new int[input.size()];
        return assign(ingredients, input, slots, counts, 0) ? counts : null;
    }

    private static boolean assign(List<MachineMaterial> ingredients, RecipeInput input, int slots, int[] counts, int next) {
        if (next == ingredients.size()) return true;
        var material = ingredients.get(next);
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = input.getItem(slot);
            if (counts[slot] != 0 || stack.getCount() < material.count()
                    || !material.ingredient().test(stack)) continue;
            counts[slot] = material.count();
            if (assign(ingredients, input, slots, counts, next + 1)) return true;
            counts[slot] = 0;
        }
        return false;
    }
}
