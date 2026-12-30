package passplease.advancedRocketry.material;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import passplease.advancedRocketry.api.Constants;

/** Also runs for the laser drill's vanilla block loot lookup. Leave custom stacks untouched. */
public final class MaterialDrops extends LootModifier {
    private static final MapCodec<MaterialDrops> CODEC = RecordCodecBuilder.mapCodec(
            instance -> codecStart(instance).apply(instance, MaterialDrops::new));

    private MaterialDrops(LootItemCondition[] conditions) { super(conditions); }

    public static void register(IEventBus bus) {
        var modifiers = DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Constants.MODID);
        modifiers.register("material_drops", () -> CODEC);
        modifiers.register(bus);
    }

    @Override public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }

    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        for (int i = 0; i < loot.size(); i++) {
            var stack = loot.get(i);
            if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) continue;
            var item = Materials.replacement(stack.getItem());
            if (item != stack.getItem()) loot.set(i, new ItemStack(item, stack.getCount()));
        }
        return loot;
    }
}
