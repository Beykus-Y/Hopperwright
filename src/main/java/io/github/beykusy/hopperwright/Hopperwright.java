package io.github.beykusy.hopperwright;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

public final class Hopperwright implements ModInitializer {
    public static final String MOD_ID = "hopperwright";
    private static final Identifier ID = Identifier.fromNamespaceAndPath(MOD_ID, "automatic_stonecutter");
    public static final AutomaticStonecutterBlock STONECUTTER = Registry.register(
        BuiltInRegistries.BLOCK, ID, new AutomaticStonecutterBlock(BlockBehaviour.Properties.of()
            .setId(ResourceKey.create(Registries.BLOCK, ID)).strength(3.5F).requiresCorrectToolForDrops()
            .pushReaction(PushReaction.IMMOVEABLE)));
    public static final Item STONECUTTER_ITEM = Registry.register(BuiltInRegistries.ITEM, ID,
        new BlockItem(STONECUTTER, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, ID)).useBlockDescriptionPrefix()));
    public static final BlockEntityType<AutomaticStonecutterEntity> STONECUTTER_ENTITY = Registry.register(
        BuiltInRegistries.BLOCK_ENTITY_TYPE, ID,
        FabricBlockEntityTypeBuilder.create(AutomaticStonecutterEntity::new, STONECUTTER).build());

    public static final MenuType<StonecutterControlMenu> STONECUTTER_MENU = Registry.register(
        BuiltInRegistries.MENU, ID, new MenuType<>(StonecutterControlMenu::new, FeatureFlagSet.of()));

    @Override public void onInitialize() {
        ResourceKey<CreativeModeTab> redstone = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("redstone_blocks"));
        CreativeModeTabEvents.modifyOutputEvent(redstone)
            .register(output -> output.insertAfter(net.minecraft.world.item.Items.HOPPER, STONECUTTER_ITEM));
    }
}
