package passplease.advancedRocketry.gametest;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.util.FluidGasGiantGas;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class FluidConfigGameTests {
    private static void checkPair(GameTestHelper helper, String name, Fluid source) {
        helper.assertTrue(source != null && source != Fluids.EMPTY, name + " source should be assigned");
        var registry = BuiltInRegistries.FLUID;
        ResourceLocation localId = ResourceLocation.fromNamespaceAndPath("advancedrocketry", name);
        ResourceLocation expectedId = registry.keySet().stream()
                .filter(id -> !id.getNamespace().equals(localId.getNamespace()))
                .filter(id -> FluidsRegister.normalizeFluidName(id.getPath())
                        .equals(FluidsRegister.normalizeFluidName(name)))
                .min(java.util.Comparator.comparing(ResourceLocation::toString))
                .orElse(localId);
        Fluid expected = registry.get(expectedId);
        helper.assertTrue(source == (expected instanceof FlowingFluid fluid ? fluid.getSource() : expected),
                "expected source for " + expectedId + ", got " + registry.getKey(source));

        // 外部流体先注册时没有本地条目，后注册时仍须校验本地兜底配对。
        ResourceLocation flowingId = localId.withPrefix("flowing_");
        if (!registry.containsKey(localId)) {
            helper.assertTrue(!registry.containsKey(flowingId), "orphan flowing entry " + flowingId);
            return;
        }
        Fluid localSource = registry.get(localId);
        Fluid flowing = registry.get(flowingId);
        helper.assertTrue(flowing != null && flowing != Fluids.EMPTY,
                "missing flowing entry " + flowingId);
        helper.assertTrue(flowing instanceof FlowingFluid, flowingId + " should be a FlowingFluid");
        helper.assertTrue(((FlowingFluid) flowing).getSource() == localSource,
                flowingId + " getSource() should return matching source entry");
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void internalFluidSourcesPairWithFlowingEntries(GameTestHelper helper) {
        checkPair(helper, "oxygen", FluidsRegister.fluidOxygen);
        checkPair(helper, "hydrogen", FluidsRegister.fluidHydrogen);
        checkPair(helper, "nitrogen", FluidsRegister.fluidNitrogen);
        checkPair(helper, "rocket_fuel", FluidsRegister.fluidRocketFuel);
        checkPair(helper, "enriched_lava", FluidsRegister.fluidEnrichedLava);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void bareFluidNameMatchesRocketFuelSource(GameTestHelper helper) {
        Optional<Fluid> camelCase = FluidsRegister.findRegisteredFluid("RocketFuel");
        Optional<Fluid> snakeCase = FluidsRegister.findRegisteredFluid("rocket_fuel");
        helper.assertTrue(camelCase.isPresent(), "RocketFuel should resolve");
        helper.assertTrue(snakeCase.isPresent(), "rocket_fuel should resolve");
        helper.assertTrue(camelCase.get() == snakeCase.get(),
                "case/underscore-insensitive lookup should return the same fluid");
        helper.assertTrue(camelCase.get() == FluidsRegister.fluidRocketFuel,
                "RocketFuel should resolve to the assigned rocket fuel source");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void qualifiedFluidNameRestrictsNamespace(GameTestHelper helper) {
        helper.assertTrue(FluidsRegister.findRegisteredFluid("oxygen").filter(f -> f == FluidsRegister.fluidOxygen).isPresent(),
                "bare oxygen should resolve across namespaces");
        helper.assertTrue(FluidsRegister.findRegisteredFluid("missingmod:oxygen").isEmpty(),
                "unknown namespace must not match oxygen");
        ResourceLocation assignedId = BuiltInRegistries.FLUID.getKey(FluidsRegister.fluidOxygen);
        helper.assertTrue(FluidsRegister.findRegisteredFluid(assignedId.toString()).orElse(null)
                        == FluidsRegister.fluidOxygen,
                "qualified " + assignedId + " should match assigned source");
        ResourceLocation localId = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "oxygen");
        helper.assertTrue(FluidsRegister.findRegisteredFluid(localId.toString())
                        .equals(BuiltInRegistries.FLUID.getOptional(localId)),
                localId + " should only resolve to the local entry when registered");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void registeringSameGasGiantGasTwiceReplacesParameters(GameTestHelper helper) {
        try {
            Field gassesField = FluidsRegister.class.getDeclaredField("gasses");
            gassesField.setAccessible(true);
            @SuppressWarnings("unchecked")
            Set<FluidGasGiantGas> gasses = (Set<FluidGasGiantGas>) gassesField.get(null);
            Set<FluidGasGiantGas> snapshot = new HashSet<>(gasses);
            try {
                Fluid fluid = Fluids.WATER;
                FluidsRegister.registerGasGiantGas(fluid, 1, 10, 0.25);
                FluidsRegister.registerGasGiantGas(fluid, 20, 30, 0.75);
                var matching = gasses.stream()
                        .filter(entry -> entry.getFluid().isSame(fluid))
                        .toList();
                helper.assertTrue(matching.size() == 1,
                        "duplicate registration should leave one entry, got " + matching.size());
                FluidGasGiantGas entry = matching.get(0);
                helper.assertTrue(entry.getMinGravity() == 20 && entry.getMaxGravity() == 30
                                && entry.getChance() == 0.75,
                        "second parameters should replace the first: " + entry.getMinGravity() + "-"
                                + entry.getMaxGravity() + " chance " + entry.getChance());
                helper.assertTrue(FluidsRegister.isGasGiantGasRegistered(fluid),
                        "gas should be queryable after registration");
            } finally {
                gasses.clear();
                gasses.addAll(snapshot);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not access gas giant gas registry", e);
        }
        helper.succeed();
    }
}
