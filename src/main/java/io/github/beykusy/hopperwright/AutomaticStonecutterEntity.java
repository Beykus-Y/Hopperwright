package io.github.beykusy.hopperwright;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class AutomaticStonecutterEntity extends BlockEntity implements WorldlyContainer {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    private static final int[] INPUT_FACE = { INPUT };
    private static final int[] OUTPUT_FACE = { OUTPUT };
    private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    private ResourceKey<Recipe<?>> selected;
    private boolean signalNeedsBaseline;
    private static final int CONTINUOUS_INTERVAL = 8; // vanilla hopper cadence
    private boolean continuous;
    private long nextContinuousCut;

    public AutomaticStonecutterEntity(BlockPos pos, BlockState state) {
        super(Hopperwright.STONECUTTER_ENTITY, pos, state);
    }

    @Override public int getContainerSize() { return items.size(); }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return items.get(slot); }
    @Override public ItemStack removeItem(int slot, int count) {
        ItemStack extracted = ContainerHelper.removeItem(items, slot, count);
        if (!extracted.isEmpty()) setChanged();
        return extracted;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) { return ContainerHelper.takeItem(items, slot); }
    @Override public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack.copyWithCount(Math.min(stack.getCount(), getMaxStackSize(stack))));
        setChanged();
    }
    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }
    @Override public void clearContent() {
        items.clear();
        setChanged();
    }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return slot == INPUT; }
    @Override public int[] getSlotsForFace(Direction side) { return side == Direction.DOWN ? OUTPUT_FACE : INPUT_FACE; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == INPUT && side != Direction.DOWN;
    }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT && side == Direction.DOWN;
    }

    boolean isContinuous() { return continuous; }

    void toggleMode() {
        continuous = !continuous;
        setChanged();
    }

    @Override public void setChanged() {
        super.setChanged();
        scheduleContinuous();
    }

    void scheduleContinuous() {
        if (continuous && !signalNeedsBaseline && !isRemoved() && level instanceof ServerLevel server
            && getBlockState().is(Hopperwright.STONECUTTER)
            && getBlockState().getValue(AutomaticStonecutterBlock.POWERED) && selected != null
            && !getItem(INPUT).isEmpty()) {
            ItemStack output = getItem(OUTPUT);
            if (output.isEmpty() || output.getCount() < getMaxStackSize(output)) {
                scheduleContinuous(server, Math.max(CONTINUOUS_INTERVAL, nextContinuousCut - server.getGameTime()));
            }
        }
    }

    private void scheduleContinuous(ServerLevel server, long delay) {
        server.scheduleTick(worldPosition, getBlockState().getBlock(), (int) delay);
    }

    void runContinuous(ServerLevel server) {
        if (!continuous || !getBlockState().getValue(AutomaticStonecutterBlock.POWERED)) return;
        // A scheduled tick from a previous mode/edge is allowed to wake the machine, not bypass the rate cap.
        long now = server.getGameTime();
        if (now < nextContinuousCut) {
            scheduleContinuous(server, nextContinuousCut - now);
            return;
        }
        nextContinuousCut = now + CONTINUOUS_INTERVAL;
        // Successful craft marks the inventory dirty and may re-arm; a stalled craft does not poll.
        processOne(server);
    }

    @Override public void setLevel(Level level) {
        super.setLevel(level);
        scheduleSignalBaseline();
    }

    private void scheduleSignalBaseline() {
        if (signalNeedsBaseline && level instanceof ServerLevel server) {
            server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    boolean consumeSignalBaseline() {
        boolean needed = signalNeedsBaseline;
        signalNeedsBaseline = false;
        return needed;
    }

    @Override protected void loadAdditional(ValueInput value) {
        super.loadAdditional(value);
        items.clear();
        ContainerHelper.loadAllItems(value, items);
        // Saved power is not evidence that the same signal persisted through chunk unload.
        // On first observation after load, establish the new level without crafting.
        signalNeedsBaseline = true;
        continuous = value.getBooleanOr("continuous", false);
        nextContinuousCut = 0;
        scheduleSignalBaseline();
        selected = value.read("selected_recipe", Identifier.CODEC)
            .map(id -> ResourceKey.create(Registries.RECIPE, id)).orElse(null);
    }
    @Override protected void saveAdditional(ValueOutput value) {
        super.saveAdditional(value);
        ContainerHelper.saveAllItems(value, items);
        if (continuous) value.putBoolean("continuous", true);
        if (selected != null) value.store("selected_recipe", Identifier.CODEC, selected.identifier());
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel && !isEmpty()) {
            NonNullList<ItemStack> removed = NonNullList.withSize(2, ItemStack.EMPTY);
            for (int i = 0; i < items.size(); i++) removed.set(i, removeItemNoUpdate(i));
            Containers.dropContents(level, pos, removed);
        }
        super.preRemoveSideEffects(pos, state);
    }

    ItemStack selectedPreview(ServerLevel serverLevel) {
        ItemStack input = getItem(INPUT);
        if (selected == null || input.isEmpty()) return ItemStack.EMPTY;
        RecipeHolder<?> holder = serverLevel.getServer().getRecipeManager().byKey(selected).orElse(null);
        if (holder == null || !(holder.value() instanceof StonecutterRecipe recipe)) return ItemStack.EMPTY;
        SingleRecipeInput recipeInput = new SingleRecipeInput(input.copyWithCount(1));
        if (!recipe.matches(recipeInput, serverLevel)) return ItemStack.EMPTY;
        ItemStack result = recipe.assemble(recipeInput);
        return result.isEmpty() || !result.isItemEnabled(serverLevel.enabledFeatures()) ? ItemStack.EMPTY : result;
    }

    boolean processOne(ServerLevel serverLevel) {
        ItemStack result = selectedPreview(serverLevel);
        if (result.isEmpty()) return false;
        ItemStack input = getItem(INPUT);
        ItemStack output = getItem(OUTPUT);
        int capacity = getMaxStackSize(result);
        if (!InventoryMath.fits(output.getCount(), result.getCount(), capacity,
                output.isEmpty() || ItemStack.isSameItemSameComponents(output, result))) return false;
        // Put both new values in their owned slots before dirtying the chunk or notifying comparators.
        items.set(INPUT, input.copyWithCount(input.getCount() - 1));
        items.set(OUTPUT, result.copyWithCount(output.getCount() + result.getCount()));
        setChanged();
        return true;
    }

    int loadFromHand(ItemStack hand, boolean creative) {
        ItemStack input = getItem(INPUT);
        if (hand.isEmpty() || (!input.isEmpty() && !ItemStack.isSameItemSameComponents(input, hand))) return 0;
        int moved = Math.min(hand.getCount(), Math.max(0, getMaxStackSize(hand) - input.getCount()));
        if (moved == 0) return 0;
        items.set(INPUT, hand.copyWithCount(input.getCount() + moved));
        if (!creative) hand.shrink(moved);
        setChanged();
        return moved;
    }

    void unloadSlot(Player player, int slot) {
        ItemStack output = getItem(slot);
        if (output.isEmpty()) return;
        Inventory inventory = player.getInventory();
        ItemStack remaining = output.copy();
        if (player.hasInfiniteMaterials()) {
            // Vanilla Inventory.add may clear leftovers for creative players even when nothing
            // was inserted. Account for the matching items actually added, including offhand.
            int before = countMatchingInventory(inventory, output);
            inventory.add(remaining);
            int inserted = countMatchingInventory(inventory, output) - before;
            remaining = output.copyWithCount(output.getCount() - Math.clamp(inserted, 0, output.getCount()));
        } else {
            inventory.add(remaining);
        }
        if (output.getCount() != remaining.getCount()) {
            items.set(slot, remaining);
            setChanged();
        }
    }

    private static int countMatchingInventory(Inventory inventory, ItemStack target) {
        ItemStack offhand = inventory.getItem(Inventory.SLOT_OFFHAND);
        int count = ItemStack.isSameItemSameComponents(offhand, target) ? offhand.getCount() : 0;
        for (ItemStack stack : inventory.getNonEquipmentItems()) {
            if (ItemStack.isSameItemSameComponents(stack, target)) count += stack.getCount();
        }
        return count;
    }

    private record Choice(ResourceKey<Recipe<?>> id, ItemStack prototype) {}

    private List<Choice> choices(ServerLevel world) {
        ItemStack input = getItem(INPUT);
        if (input.isEmpty()) return List.of();
        SingleRecipeInput recipeInput = new SingleRecipeInput(input.copyWithCount(1));
        List<Choice> results = new ArrayList<>();
        for (RecipeHolder<?> entry : world.getServer().getRecipeManager().getRecipes()) {
            if (entry.value() instanceof StonecutterRecipe stone && stone.matches(recipeInput, world)) {
                ItemStack output = stone.assemble(recipeInput);
                if (!output.isEmpty() && output.isItemEnabled(world.enabledFeatures())) {
                    results.add(new Choice(entry.id(), output));
                }
            }
        }
        results.sort(Comparator.comparing(choice -> choice.id.identifier().toString()));
        return results;
    }

    Component selectSample(ServerLevel world, ItemStack sample) {
        for (Choice choice : choices(world)) {
            if (ItemStack.isSameItemSameComponents(sample, choice.prototype)) {
                selected = choice.id;
                setChanged();
                return Component.translatable("message.hopperwright.selected", choice.prototype.getHoverName());
            }
        }
        return Component.translatable("message.hopperwright.no_matching_sample");
    }

    Component cycleRecipe(ServerLevel world) {
        return moveRecipe(world, 1)
            ? Component.translatable("message.hopperwright.selected", selectedPreview(world).getHoverName())
            : Component.translatable("message.hopperwright.no_recipes");
    }

    boolean moveRecipe(ServerLevel world, int step) {
        List<Choice> choices = choices(world);
        if (choices.isEmpty()) return false;
        int next = step < 0 ? choices.size() - 1 : 0;
        for (int i = 0; i < choices.size(); i++) {
            if (choices.get(i).id.equals(selected)) {
                next = Math.floorMod(i + step, choices.size());
                break;
            }
        }
        ResourceKey<Recipe<?>> nextId = choices.get(next).id;
        if (!nextId.equals(selected)) {
            selected = nextId;
            setChanged();
        } else {
            // Explicit reselection also allows a powered machine to retry after a datapack reload.
            scheduleContinuous();
        }
        return true;
    }

    Component status(ServerLevel world) {
        Component recipe = selected == null ? Component.translatable("message.hopperwright.unconfigured")
            : world.getServer().getRecipeManager().byKey(selected)
                .filter(holder -> holder.value() instanceof StonecutterRecipe)
                .map(holder -> {
                    ItemStack preview = selectedPreview(world);
                    return preview.isEmpty() ? Component.translatable("message.hopperwright.no_matching_input")
                        : preview.getHoverName();
                })
                .orElse(Component.translatable("message.hopperwright.missing_recipe"));
        return Component.translatable("message.hopperwright.status", recipe, getItem(INPUT).getCount(), getItem(OUTPUT).getCount());
    }
}
