package io.github.beykusy.hopperwright;

import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class StonecutterGameTests {
    private static final BlockPos MACHINE = new BlockPos(3, 3, 3);
    private static final BlockPos SIGNAL = MACHINE.east();

    @GameTest(maxTicks = 20)
    public void risingEdgeAndHeldPower(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 3);
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        test.assertTrue(machine.getItem(0).getCount() == 2, "first edge should consume one stone");
        test.assertTrue(machine.getItem(1).getCount() == 2, "one stone must cut into two slabs");
        test.runAfterDelay(5, () -> {
            test.assertTrue(machine.getItem(0).getCount() == 2, "held power must not process more items");
            test.setBlock(SIGNAL, Blocks.AIR);
            test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
            test.assertTrue(machine.getItem(0).getCount() == 1, "second edge should consume exactly one");
            test.assertTrue(machine.getItem(1).getCount() == 4, "second edge must add two slabs");
            test.succeed();
        });
    }

    @GameTest
    public void blockedOutputDoesNotConsumeInput(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 3);
        machine.setItem(1, new ItemStack(Items.STONE_SLAB, 63));
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        test.assertTrue(machine.getItem(0).getCount() == 3, "partial capacity must not consume input");
        test.assertTrue(machine.getItem(1).getCount() == 63, "must not create a partial craft");
        test.setBlock(SIGNAL, Blocks.AIR);
        machine.setItem(1, new ItemStack(Items.IRON_INGOT, 1));
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        test.assertTrue(machine.getItem(0).getCount() == 3, "different output item must not consume input");
        test.assertTrue(machine.getItem(1).is(Items.IRON_INGOT), "incompatible output must stay intact");
        test.setBlock(SIGNAL, Blocks.AIR);
        machine.setItem(1, ItemStack.EMPTY);
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        test.assertTrue(machine.getItem(0).getCount() == 2, "craft must resume on next edge");
        test.succeed();
    }

    @GameTest(maxTicks = 100)
    public void realHoppersRouteOnlyInputAndOutput(GameTestHelper test) {
        test.setBlock(MACHINE, Hopperwright.STONECUTTER);
        AutomaticStonecutterEntity machine = test.getBlockEntity(MACHINE, AutomaticStonecutterEntity.class);
        test.setBlock(MACHINE.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        test.setBlock(MACHINE.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity top = test.getBlockEntity(MACHINE.above(), HopperBlockEntity.class);
        HopperBlockEntity bottom = test.getBlockEntity(MACHINE.below(), HopperBlockEntity.class);
        top.setItem(0, new ItemStack(Items.STONE, 3));
        test.runAfterDelay(32, () -> {
            test.assertTrue(top.getItem(0).isEmpty(), "top hopper must supply all input");
            test.assertTrue(machine.getItem(0).getCount() == 3, "bottom hopper must not siphon raw input");
            test.assertTrue(bottom.isEmpty(), "bottom hopper must see no raw input");
            machine.selectSample(test.getLevel(), new ItemStack(Items.STONE_SLAB));
            test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        });
        test.runAfterDelay(65, () -> {
            test.assertTrue(machine.getItem(0).getCount() == 2, "one pulse must process one input");
            test.assertTrue(machine.getItem(1).isEmpty(), "bottom hopper should empty the output slot");
            int slabs = 0;
            for (int i = 0; i < bottom.getContainerSize(); i++) {
                ItemStack stack = bottom.getItem(i);
                if (stack.is(Items.STONE_SLAB)) slabs += stack.getCount();
            }
            test.assertTrue(slabs == 2, "bottom hopper must get exactly two slabs");
            test.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void freeingHopperBackpressureRequiresFreshEdge(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 3);
        test.setBlock(MACHINE.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity bottom = test.getBlockEntity(MACHINE.below(), HopperBlockEntity.class);
        for (int i = 0; i < bottom.getContainerSize(); i++) {
            bottom.setItem(i, new ItemStack(Items.DIRT, 64));
        }
        machine.setItem(AutomaticStonecutterEntity.OUTPUT, new ItemStack(Items.STONE_SLAB, 63));
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);

        test.runAfterDelay(16, () -> {
            test.assertTrue(machine.getItem(AutomaticStonecutterEntity.INPUT).getCount() == 3
                && machine.getItem(AutomaticStonecutterEntity.OUTPUT).getCount() == 63,
                "a full output hopper must not make a blocked craft consume input");
            bottom.setItem(0, ItemStack.EMPTY);
        });

        test.runAfterDelay(50, () -> {
            int drained = bottom.getItem(0).getCount();
            int output = machine.getItem(AutomaticStonecutterEntity.OUTPUT).getCount();
            test.assertTrue(bottom.getItem(0).is(Items.STONE_SLAB) && drained > 0 && drained + output == 63,
                "a real hopper must relieve backpressure without creating or losing old output");
            test.assertTrue(machine.getItem(AutomaticStonecutterEntity.INPUT).getCount() == 3,
                "free space must not retry a blocked edge while the signal remains high");
            test.setBlock(SIGNAL, Blocks.AIR);
            test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
            test.assertTrue(machine.getItem(AutomaticStonecutterEntity.INPUT).getCount() == 2,
                "the next rising edge must consume one input");
            test.assertTrue(machine.getItem(AutomaticStonecutterEntity.OUTPUT).getCount() + bottom.getItem(0).getCount() == 65,
                "the next rising edge must add exactly two slabs");
            test.succeed();
        });
    }

    @GameTest
    public void savedRecipeAndInventoryRoundTrip(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 4);
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        CompoundTag tag = machine.saveWithoutMetadata(test.getLevel().registryAccess());
        AutomaticStonecutterEntity restored = new AutomaticStonecutterEntity(test.absolutePos(MACHINE), test.getBlockState(MACHINE));
        restored.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, test.getLevel().registryAccess(), tag));
        test.assertTrue(restored.getItem(0).getCount() == 3, "input must persist");
        test.assertTrue(restored.getItem(1).getCount() == 2, "output must persist");
        test.assertTrue(restored.processOne(test.getLevel()), "selected recipe must persist without re-selection");
        test.assertTrue(restored.getItem(0).getCount() == 2 && restored.getItem(1).getCount() == 4,
            "restored inventory must process exactly one craft");
        test.succeed();
    }

    @GameTest
    public void removalReturnsOwnedInventoryOnce(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 3);
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        BlockPos absolute = test.absolutePos(MACHINE);
        test.setBlock(MACHINE, Blocks.AIR);
        test.setBlock(MACHINE, Blocks.AIR);
        int stones = 0, slabs = 0;
        for (ItemEntity e : test.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(absolute).inflate(1.0))) {
            if (e.getItem().is(Items.STONE)) stones += e.getItem().getCount();
            if (e.getItem().is(Items.STONE_SLAB)) slabs += e.getItem().getCount();
        }
        test.assertTrue(stones == 2 && slabs == 2, "removal must drop each remaining owned stack exactly once");
        test.assertTrue(machine.isEmpty(), "removed block entity must no longer own either stack");
        test.succeed();
    }

    @GameTest
    public void changingInputDoesNotChangeLockedRecipe(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 2);
        machine.setItem(0, new ItemStack(Items.COBBLESTONE, 2));
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        test.assertTrue(machine.getItem(0).getCount() == 2, "old recipe must not consume a different input");
        test.assertTrue(machine.getItem(1).isEmpty(), "must not automatically switch recipes");
        test.succeed();
    }

    @GameTest
    public void packagedCraftingRecipeIsLoaded(GameTestHelper test) {
        var key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("hopperwright", "automatic_stonecutter"));
        var recipe = test.getLevel().getServer().getRecipeManager().byKey(key);
        test.assertTrue(recipe.isPresent() && recipe.get().value().getType() == RecipeType.CRAFTING,
            "packaged machine crafting recipe must be loaded by the actual server");
        test.succeed();
    }

    @GameTest
    public void actualBlockUseAndTwoPlayersCannotClaimSameOutput(GameTestHelper test) {
        test.setBlock(MACHINE, Hopperwright.STONECUTTER);
        AutomaticStonecutterEntity machine = test.getBlockEntity(MACHINE, AutomaticStonecutterEntity.class);
        Player first = test.makeMockPlayer(GameType.SURVIVAL);
        Player second = test.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = test.absolutePos(MACHINE);
        first.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 3));
        test.useBlock(MACHINE, first, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        test.assertTrue(first.getMainHandItem().isEmpty() && machine.getItem(0).getCount() == 3,
            "a survival input click must transfer, not copy, the held stack");
        first.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_SLAB));
        test.useBlock(MACHINE, first);
        test.assertTrue(first.getMainHandItem().getCount() == 1, "the selector sample must not be consumed");
        first.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        first.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 1.5);
        second.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
        StonecutterControlMenu firstMenu = new StonecutterControlMenu(1, first.getInventory(), machine, test.getLevel());
        StonecutterControlMenu secondMenu = new StonecutterControlMenu(2, second.getInventory(), machine, test.getLevel());
        test.assertTrue(firstMenu.stillValid(first) && secondMenu.stillValid(second), "nearby owners can use the machine");
        test.assertTrue(firstMenu.quickMoveStack(first, AutomaticStonecutterEntity.OUTPUT).getCount() == 2,
            "first menu takes the real output");
        test.assertTrue(secondMenu.quickMoveStack(second, AutomaticStonecutterEntity.OUTPUT).isEmpty(),
            "second menu cannot claim the same output through stale state");
        test.assertTrue(first.getInventory().countItem(Items.STONE_SLAB) == 2
            && second.getInventory().countItem(Items.STONE_SLAB) == 0 && machine.getItem(1).isEmpty(),
            "the two menus and machine together conserve both slabs");
        test.succeed();
    }

    @GameTest
    public void recoveryNeverVoidsFullOrPartialInventoryRemainders(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 3);
        for (GameType gameType : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            Player player = test.makeMockPlayer(gameType);
            gameType.updatePlayerAbilities(player.getAbilities());
            test.assertTrue(player.hasInfiniteMaterials() == (gameType == GameType.CREATIVE),
                "fixture must exercise the actual vanilla creative-inventory behavior");
            var inventory = player.getInventory();
            for (int i = 0; i < inventory.getNonEquipmentItems().size(); i++) {
                inventory.setItem(i, new ItemStack(Items.DIRT, 64));
            }
            machine.setItem(AutomaticStonecutterEntity.OUTPUT, new ItemStack(Items.STONE_SLAB, 5));
            machine.unloadSlot(player, AutomaticStonecutterEntity.INPUT);
            machine.unloadSlot(player, AutomaticStonecutterEntity.OUTPUT);
            test.assertTrue(machine.getItem(AutomaticStonecutterEntity.INPUT).getCount() == 3
                && machine.getItem(AutomaticStonecutterEntity.OUTPUT).getCount() == 5,
                gameType + " full inventory must leave both machine slots untouched");

            var namedSlabs = new ItemStack(Items.STONE_SLAB, 60);
            namedSlabs.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal("Different slab stack"));
            inventory.setItem(1, new ItemStack(Items.STONE_SLAB, 62));
            inventory.setItem(2, namedSlabs);
            machine.unloadSlot(player, AutomaticStonecutterEntity.OUTPUT);
            test.assertTrue(inventory.getItem(1).getCount() == 64 && inventory.getItem(2).getCount() == 60
                && machine.getItem(AutomaticStonecutterEntity.OUTPUT).getCount() == 3,
                gameType + " receives only two slabs; all three remaining slabs must stay in the machine");
            machine.unloadSlot(player, AutomaticStonecutterEntity.OUTPUT);
            test.assertTrue(machine.getItem(AutomaticStonecutterEntity.OUTPUT).getCount() == 3,
                gameType + " repeated recovery must not void or duplicate the remaining slabs");
        }
        test.succeed();
    }

    @GameTest(maxTicks = 20)
    public void reloadedPowerSynchronizesWithoutCrafting(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 3);
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        CompoundTag tag = machine.saveWithoutMetadata(test.getLevel().registryAccess());
        test.setBlock(SIGNAL, Blocks.AIR);
        test.setBlock(MACHINE, test.getBlockState(MACHINE).setValue(AutomaticStonecutterBlock.POWERED, true));
        test.getBlockEntity(MACHINE, AutomaticStonecutterEntity.class)
            .loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, test.getLevel().registryAccess(), tag));
        test.runAfterDelay(3, () -> {
            AutomaticStonecutterEntity restored = test.getBlockEntity(MACHINE, AutomaticStonecutterEntity.class);
            test.assertTrue(!test.getBlockState(MACHINE).getValue(AutomaticStonecutterBlock.POWERED),
                "saved HIGH must synchronize to the actual LOW signal");
            test.assertTrue(restored.getItem(0).getCount() == 2 && restored.getItem(1).getCount() == 2,
                "load-time signal synchronization must not craft");
            test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
            test.assertTrue(restored.getItem(0).getCount() == 1 && restored.getItem(1).getCount() == 4,
                "the first real edge after synchronization must craft");
            test.succeed();
        });
    }

    @GameTest
    public void missingRecipeAndDeniedSidesFailClosed(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 3);
        test.assertTrue(!machine.canPlaceItemThroughFace(AutomaticStonecutterEntity.OUTPUT,
            new ItemStack(Items.STONE_SLAB), Direction.DOWN), "bottom output must never accept insertion");
        test.assertTrue(!machine.canTakeItemThroughFace(AutomaticStonecutterEntity.INPUT,
            new ItemStack(Items.STONE), Direction.UP), "top must never extract input");
        test.assertTrue(!machine.canTakeItemThroughFace(AutomaticStonecutterEntity.INPUT,
            new ItemStack(Items.STONE), Direction.NORTH), "horizontal face must never extract input");
        CompoundTag tag = machine.saveWithoutMetadata(test.getLevel().registryAccess());
        tag.putString("selected_recipe", "hopperwright:pretend_removed_recipe");
        machine.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, test.getLevel().registryAccess(), tag));
        test.assertTrue(!machine.processOne(test.getLevel()) && machine.getItem(0).getCount() == 3
            && machine.getItem(1).isEmpty(), "removed datapack recipe must not consume input or fall back");
        test.succeed();
    }

    @GameTest(maxTicks = 80)
    public void continuousCadenceAndBackpressure(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 4);
        machine.toggleMode();
        machine.setItem(AutomaticStonecutterEntity.OUTPUT, new ItemStack(Items.STONE_SLAB, 63));
        test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        test.runAfterDelay(12, () -> {
            test.assertTrue(machine.getItem(0).getCount() == 4 && machine.getItem(1).getCount() == 63,
                "continuous full/partial backpressure must not consume input");
            machine.removeItem(AutomaticStonecutterEntity.OUTPUT, 3);
            // Refill/reselection should not create multiple scheduled cuts in one tick.
            machine.setChanged();
            machine.setChanged();
        });
        test.runAfterDelay(25, () -> {
            test.assertTrue(machine.getItem(0).getCount() == 3 && machine.getItem(1).getCount() == 62,
                "freed capacity resumes exactly one craft after eight ticks");
        });
        test.runAfterDelay(34, () -> {
            test.assertTrue(machine.getItem(0).getCount() == 2 && machine.getItem(1).getCount() == 64,
                "one further scheduled cut fills the output at the rate limit");
            test.setBlock(SIGNAL, Blocks.AIR);
            machine.removeItem(AutomaticStonecutterEntity.OUTPUT, 64);
        });
        test.runAfterDelay(48, () -> {
            test.assertTrue(machine.getItem(0).getCount() == 2 && machine.getItem(1).isEmpty(),
                "turning power off cancels meaningful processing even with room");
            test.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        });
        test.runAfterDelay(68, () -> {
            test.assertTrue(machine.getItem(0).isEmpty() && machine.getItem(1).getCount() == 4,
                "held power performs two bounded cuts and never manufactures a fifth slab");
            test.succeed();
        });
    }

    @GameTest
    public void modeAndMenuKeepServerAuthority(GameTestHelper test) {
        AutomaticStonecutterEntity machine = place(test, 2);
        Player near = test.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = test.absolutePos(MACHINE);
        near.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 1.5);
        StonecutterControlMenu menu = new StonecutterControlMenu(1, near.getInventory(), machine, test.getLevel());
        test.assertTrue(menu.stillValid(near) && !machine.isContinuous(), "saved/default mode is pulse");
        test.assertTrue(menu.clickMenuButton(near, StonecutterControlMenu.NEXT),
            "valid recipe can be selected using the authoritative input");
        menu.broadcastChanges();
        test.assertTrue(menu.getSlot(StonecutterControlMenu.PREVIEW).hasItem()
            && !menu.getSlot(StonecutterControlMenu.PREVIEW).mayPickup(near)
            && !menu.getSlot(StonecutterControlMenu.PREVIEW).mayPlace(new ItemStack(Items.STONE))
            && !menu.canDragTo(menu.getSlot(StonecutterControlMenu.PREVIEW))
            && menu.quickMoveStack(near, StonecutterControlMenu.PREVIEW).isEmpty(),
            "a live recipe preview cannot be used as storage or extracted");
        menu.clicked(StonecutterControlMenu.PREVIEW, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, near);
        test.assertTrue(menu.getCarried().isEmpty() && machine.getItem(1).isEmpty(), "preview click is inert");
        test.assertTrue(!menu.clickMenuButton(near, 97) && !machine.isContinuous(), "unrecognized requests do nothing");
        test.assertTrue(menu.clickMenuButton(near, StonecutterControlMenu.TOGGLE) && machine.isContinuous(),
            "server toggles this machine's mode");
        CompoundTag tag = machine.saveWithoutMetadata(test.getLevel().registryAccess());
        AutomaticStonecutterEntity restored = new AutomaticStonecutterEntity(at, test.getBlockState(MACHINE));
        restored.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, test.getLevel().registryAccess(), tag));
        test.assertTrue(restored.isContinuous(), "continuous mode persists through the real NBT codec");
        near.setPos(at.getX() + 30.0, at.getY(), at.getZ());
        test.assertTrue(!menu.stillValid(near) && !menu.clickMenuButton(near, StonecutterControlMenu.TOGGLE)
            && machine.isContinuous(), "distant stale menu cannot change mode");
        test.succeed();
    }

    private AutomaticStonecutterEntity place(GameTestHelper test, int input) {
        test.setBlock(MACHINE, Hopperwright.STONECUTTER);
        AutomaticStonecutterEntity machine = test.getBlockEntity(MACHINE, AutomaticStonecutterEntity.class);
        machine.setItem(0, new ItemStack(Items.STONE, input));
        machine.selectSample(test.getLevel(), new ItemStack(Items.STONE_SLAB));
        return machine;
    }
}
