package io.github.beykusy.hopperwright;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Real rendered Minecraft client with an isolated integrated world, no external session. */
public final class StonecutterClientSmoke implements FabricClientGameTest {
    private static final String BLOCK = "hopperwright:automatic_stonecutter";

    @Override public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            BlockPos cutter = context.computeOnClient(client -> client.player.blockPosition().east().east());
            world.getServer().runCommand("setblock " + coordinates(cutter) + " " + BLOCK);
            context.waitFor(client -> client.level.getBlockState(cutter).is(Hopperwright.STONECUTTER));
            world.getConnection().waitForChunksRender();
            context.getInput().lookAt(cutter);
            context.waitTick();

            String name = context.computeOnClient(client ->
                Component.translatable("block.hopperwright.automatic_stonecutter").getString());
            if (!name.equals("Automatic Stonecutter")) throw new AssertionError("Unexpected English label: " + name);
            context.takeScreenshot(TestScreenshotOptions.of("hopperwright_unpowered").disableCounterPrefix());

            world.getServer().runCommand("setblock " + coordinates(cutter.south()) + " minecraft:redstone_block");
            context.waitFor(client -> {
                var state = client.level.getBlockState(cutter);
                return state.is(Hopperwright.STONECUTTER) && state.getValue(AutomaticStonecutterBlock.POWERED);
            });
            world.getConnection().waitForChunksRender();
            context.takeScreenshot(TestScreenshotOptions.of("hopperwright_powered").disableCounterPrefix());
        }
        System.out.println("HOPPERWRIGHT_CLIENT_SMOKE_PASSED");
    }

    private static String coordinates(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
