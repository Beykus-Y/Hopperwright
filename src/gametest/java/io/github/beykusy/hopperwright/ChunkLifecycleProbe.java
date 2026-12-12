package io.github.beykusy.hopperwright;

import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Observatory for the packaged dedicated test only; never included in the release JAR. */
public final class ChunkLifecycleProbe implements DedicatedServerModInitializer {
    private static final BlockPos POS = new BlockPos(16384, 100, 16384);
    private boolean observedUnload;

    @Override public void onInitializeServer() {
        if (!Boolean.getBoolean("hopperwright.lifecycleProbe")) return;
        if (Boolean.getBoolean("hopperwright.tickBenchmark")) {
            ServerTickEvents.START_SERVER_TICK.register(this::captureBenchmark);
        }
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

    // Benchmark-only clock: all scenarios get identical signals above the same 256 positions.
    private static final BlockPos CONTROL = new BlockPos(16384, 122, 16384);
    private final BlockPos[] clock = java.util.stream.IntStream.range(0, 256)
        .mapToObj(i -> new BlockPos(16384 + i / 16, 121, 16384 + i % 16)).toArray(BlockPos[]::new);
    private final BlockPos[] hopperClock = java.util.stream.IntStream.range(0, 64)
        .mapToObj(i -> new BlockPos(16385 + 2 * (i / 8), 120, 16384 + 2 * (i % 8))).toArray(BlockPos[]::new);
    private final boolean withHoppers = Boolean.getBoolean("hopperwright.benchmarkHoppers");
    private int benchmarkTicks;
    private int pulses;
    private long sampleStart;
    private long[] firstWindow;

    private void captureBenchmark(net.minecraft.server.MinecraftServer server) {
        var world = server.overworld();
        if (world.getChunkSource().getChunkNow(1024, 1024) == null
            || !world.getBlockState(CONTROL).is(Blocks.EMERALD_BLOCK)) {
            benchmarkTicks = pulses = 0;
            firstWindow = null;
            return;
        }
        var ring = server.getTickTimesNanos(); // built-in processing durations, excluding tick-rate pacing
        int span = ring.length;
        int tick = benchmarkTicks++;
        if (tick == 2 * span) sampleStart = System.nanoTime();
        if (tick == 3 * span) firstWindow = ring.clone();
        if (tick == 4 * span) {
            var end = System.nanoTime();
            // The ring was completely overwritten between snapshots. Print only after both windows.
            System.out.printf("HOPPERWRIGHT_TICK_BENCH %d %d %d %s %s%n", span, end - sampleStart, pulses,
                java.util.Arrays.toString(firstWindow), java.util.Arrays.toString(ring));
            return;
        }
        if (tick >= 4 * span || (tick % 20 != 0 && tick % 20 != 10)) return;
        var state = tick % 20 == 0 ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
        if (tick % 20 == 0) pulses++;
        for (var pos : withHoppers ? hopperClock : clock) world.setBlockAndUpdate(pos, state);
    }
}
