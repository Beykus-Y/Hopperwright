package io.github.beykusy.hopperwright;

final class InventoryMath {
    private InventoryMath() {}
    static boolean fits(int existing, int incoming, int capacity, boolean compatible) {
        return compatible && existing >= 0 && incoming > 0 && existing <= capacity && incoming <= capacity - existing;
    }
}
