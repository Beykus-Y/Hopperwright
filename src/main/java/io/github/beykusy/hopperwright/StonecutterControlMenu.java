package io.github.beykusy.hopperwright;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class StonecutterControlMenu extends AbstractContainerMenu {
    public static final int PREVIOUS = 0;
    public static final int NEXT = 1;
    public static final int TOGGLE = 2;
    static final int PREVIEW = 2;
    private static final int FIRST_PLAYER_SLOT = PREVIEW + 1;
    private final AutomaticStonecutterEntity machine;
    private final ServerLevel serverLevel;
    private final SimpleContainer preview = new SimpleContainer(1);
    private final DataSlot mode;

    // Client inventory and preview contents are synchronized by vanilla; the server always owns the machine.
    public StonecutterControlMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(2), null, null);
    }

    StonecutterControlMenu(int id, Inventory inventory, AutomaticStonecutterEntity machine, ServerLevel level) {
        this(id, inventory, machine, machine, level);
    }

    private StonecutterControlMenu(int id, Inventory inventory, Container storage,
                                  AutomaticStonecutterEntity machine, ServerLevel level) {
        super(Hopperwright.STONECUTTER_MENU, id);
        this.machine = machine;
        this.serverLevel = level;
        addSlot(new Slot(storage, AutomaticStonecutterEntity.INPUT, 26, 34, Slot.Section.INPUT));
        addSlot(new Slot(storage, AutomaticStonecutterEntity.OUTPUT, 134, 34, Slot.Section.RESULT) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        addSlot(new Slot(preview, 0, 80, 34, Slot.Section.CONTAINER) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
            @Override public boolean isFake() { return true; }
        });
        addStandardInventorySlots(inventory, 8, 104);
        mode = addDataSlot(DataSlot.standalone());
        refreshControls();
    }

    public boolean continuous() { return mode.get() != 0; }

    private void refreshControls() {
        if (machine == null) return;
        mode.set(machine.isContinuous() ? 1 : 0);
        preview.setItem(0, machine.selectedPreview(serverLevel));
    }

    @Override public void broadcastChanges() {
        refreshControls();
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return machine == null || (!player.isSpectator() && player.mayBuild() && machine.stillValid(player));
    }

    @Override public boolean clickMenuButton(Player player, int action) {
        if (machine == null || !stillValid(player)) return false;
        // Never accept a client-provided recipe or ItemStack; resolve from current server input.
        return switch (action) {
            case PREVIOUS -> machine.moveRecipe(serverLevel, -1);
            case NEXT -> machine.moveRecipe(serverLevel, 1);
            case TOGGLE -> { machine.toggleMode(); yield true; }
            default -> false;
        };
    }

    @Override public void clicked(int index, int button, ContainerInput input, Player player) {
        if (index != PREVIEW) super.clicked(index, button, input, player);
    }

    @Override public boolean canDragTo(Slot slot) {
        return slot.index != PREVIEW && super.canDragTo(slot);
    }

    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.index != PREVIEW && super.canTakeItemForPickAll(stack, slot);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || index == PREVIEW) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < FIRST_PLAYER_SLOT
            ? moveItemStackTo(stack, FIRST_PLAYER_SLOT, slots.size(), true)
            : moveItemStackTo(stack, AutomaticStonecutterEntity.INPUT, AutomaticStonecutterEntity.INPUT + 1, false);
        if (!moved || original.getCount() == stack.getCount()) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
