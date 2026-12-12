package io.github.beykusy.hopperwright;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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

            world.getServer().runCommand("setblock " + coordinates(cutter.south()) + " minecraft:air");
            world.getServer().runCommand("item replace block " + coordinates(cutter)
                + " container.0 with minecraft:stone 3");
            context.runOnClient(client -> client.gameMode.useItemOn(client.player,
                InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(cutter), Direction.WEST, cutter, false)));
            context.waitForScreen(StonecutterControlScreen.class);
            context.waitFor(client -> client.gui.screen() instanceof StonecutterControlScreen screen
                && screen.getMenu().getSlot(0).getItem().is(Items.STONE)
                && screen.getMenu().getSlot(0).getItem().getCount() == 3
                && !screen.getMenu().continuous());
            context.clickScreenButton(">");
            context.waitFor(client -> client.gui.screen() instanceof StonecutterControlScreen screen
                && screen.getMenu().getSlot(StonecutterControlMenu.PREVIEW).hasItem()
                && screen.getMenu().getSlot(1).getItem().isEmpty());
            context.clickScreenButton("Mode: one cut per pulse");
            context.waitFor(client -> client.gui.screen() instanceof StonecutterControlScreen screen
                && screen.getMenu().continuous());
            context.takeScreenshot(TestScreenshotOptions.of("hopperwright_controls").disableCounterPrefix());
            world.getServer().runCommand("setblock " + coordinates(cutter.south()) + " minecraft:redstone_block");
            context.waitFor(client -> client.gui.screen() instanceof StonecutterControlScreen screen
                && screen.getMenu().getSlot(0).getItem().isEmpty()
                && !screen.getMenu().getSlot(1).getItem().isEmpty());
            System.out.println("HOPPERWRIGHT_CLIENT_CONTROLS_PASSED");
        }
        System.out.println("HOPPERWRIGHT_CLIENT_SMOKE_PASSED");
    }

    private static String coordinates(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
