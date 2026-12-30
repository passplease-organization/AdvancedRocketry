package passplease.advancedRocketry.multiblock;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.api.multiblock.MultiBlockStructure;

public class MultiBlockRegister {
    public static final BlockCapability<MultiBlockController, Void> CONTROLLER = BlockCapability.createVoid(
            ResourceLocation.fromNamespaceAndPath("advancedrocketry", "multiblock_controller"),
            MultiBlockController.class);

    public static final BlockCapability<MultiBlockStructure, Void> STRUCTURE = BlockCapability.createVoid(
            ResourceLocation.fromNamespaceAndPath("advancedrocketry", "multiblock_structure"),
            MultiBlockStructure.class);

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, "advancedrocketry");
    public static final DeferredHolder<SoundEvent, SoundEvent> LATHE_SOUND = SOUNDS.register("lathe",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("advancedrocketry", "lathe")));
    public static final DeferredHolder<SoundEvent, SoundEvent> CUTTING_MACHINE_SOUND = SOUNDS.register("cuttingmachine",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("advancedrocketry", "cuttingmachine")));
    public static final DeferredHolder<SoundEvent, SoundEvent> CRYSTALLIZER_SOUND = SOUNDS.register("crystallizer",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("advancedrocketry", "crystallizer")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTROLYSER_SOUND = SOUNDS.register("electrolyser",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("advancedrocketry", "electrolyser")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ROLLING_MACHINE_SOUND = SOUNDS.register("rollingmachine",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("advancedrocketry", "rollingmachine")));

    public static final DeferredHolder<SoundEvent, SoundEvent> PRECISION_ASSEMBLER_SOUND = SOUNDS.register("precass",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("advancedrocketry", "precass")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRIC_ARC_FURNACE_SOUND = SOUNDS.register("electricarcfurnace",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("advancedrocketry", "electricarcfurnace")));

    public static final DeferredHolder<SoundEvent, SoundEvent> GRAVITY_SOUND = SOUNDS.register("gravityohhh",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.parse("advancedrocketry:gravityohhh")));

    public static final DeferredHolder<SoundEvent, SoundEvent> RAILGUN_SOUND = SOUNDS.register("railgunbang",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.parse("advancedrocketry:railgunbang")));

    public static final DeferredHolder<SoundEvent, SoundEvent> LARGE_MACHINE_SOUND = SOUNDS.register("machinelarge",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.parse("advancedrocketry:machinelarge")));

    public static final DimensionGravity GRAVITY = new DimensionGravity();
    public static final MultiblockDefinitions DEFINITIONS = new MultiblockDefinitions();

    public static void register(IEventBus modBus) {
        MultiblockBindings.register(modBus);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Load event) ->
                passplease.advancedRocketry.tile.multiblock.TileRocketBuilder.chunkChanged(event));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Unload event) ->
                passplease.advancedRocketry.tile.multiblock.TileRocketBuilder.chunkChanged(event));
        modBus.addListener(MultiblockChunkLoader::register);
        SOUNDS.register(modBus);
        NeoForge.EVENT_BUS.addListener(MultiBlockRegister::addReloadListener);
        NeoForge.EVENT_BUS.addListener(passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.LaserDrillOres::tagsUpdated);
    }
    private static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(DEFINITIONS);
        event.addListener(GRAVITY);
    }
}
