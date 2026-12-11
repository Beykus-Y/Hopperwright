package io.github.beykusy.hopperwright;

import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Observatory for the packaged dedicated test only; never included in the release JAR. */
public final class ChunkLifecycleProbe implements DedicatedServerModInitializer {
    private static final BlockPos POS = new BlockPos(16384, 100, 16384);
    private boolean observedUnload;

    @Override public void onInitializeServer() {
        if (!Boolean.getBoolean("hopperwright.lifecycleProbe")) return;
        ServerChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> {
            if (world.dimension().equals(Level.OVERWORLD)
                && chunk.getPos().x() == 1024 && chunk.getPos().z() == 1024) observedUnload = true;
        });
        ServerTickEvents.END_LEVEL_TICK.register(world -> {
            if (!observedUnload || !world.dimension().equals(Level.OVERWORLD)) return;
            if (world.getChunkSource().getChunkNow(1024, 1024) == null
                && !world.isPositionEntityTicking(POS)) {
                observedUnload = false;
                System.out.println("HOPPERWRIGHT_PROBE_UNLOADED");
            }
        });
    }
}
