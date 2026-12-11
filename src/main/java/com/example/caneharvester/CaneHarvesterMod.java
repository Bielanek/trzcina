package com.example.caneharvester;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Automatyczne zbieranie trzciny cukrowej.
 * Niszczy blok trzciny znajdujący się nad podstawą (poziom 2),
 * dzięki czemu wszystko powyżej wypada jako przedmioty,
 * a dolny blok zostaje i trzcina może odrosnąć.
 *
 * Klawisz J = włącz/wyłącz.
 */
public class CaneHarvesterMod implements ClientModInitializer {

    private static final int RANGE = 4;              // promień skanowania w blokach
    private static final double REACH_SQ = 4.5 * 4.5; // maksymalny zasięg do bloku
    private static final int COOLDOWN_TICKS = 2;      // przerwa między niszczeniem

    private static KeyBinding toggleKey;
    private static boolean enabled = false;
    private static int cooldown = 0;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.caneharvester.toggle",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_J,
                KeyBinding.Category.create(Identifier.of("caneharvester", "main"))
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
    }

    private void onTick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) {
            return;
        }

        while (toggleKey.wasPressed()) {
            enabled = !enabled;
            client.player.sendMessage(
                    Text.literal("Auto-trzcina: " + (enabled ? "WŁĄCZONA" : "WYŁĄCZONA")), true);
        }

        if (!enabled) return;

        if (cooldown > 0) {
            cooldown--;
            return;
        }

        BlockPos target = findNearestTarget(client);
        if (target == null) return;

        client.interactionManager.attackBlock(target, Direction.DOWN);
        client.player.swingHand(Hand.MAIN_HAND);
        cooldown = COOLDOWN_TICKS;
    }

    /** Szuka najbliższego bloku trzciny, który leży na poziomie 2 (nad podstawą). */
    private BlockPos findNearestTarget(MinecraftClient client) {
        BlockPos center = client.player.getBlockPos();
        Vec3d eye = client.player.getEyePos();

        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;

        for (int dx = -RANGE; dx <= RANGE; dx++) {
            for (int dy = -RANGE; dy <= RANGE; dy++) {
                for (int dz = -RANGE; dz <= RANGE; dz++) {
                    BlockPos pos = center.add(dx, dy, dz);
                    if (!isSecondLevelCane(client, pos)) continue;

                    double dist = eye.squaredDistanceTo(Vec3d.ofCenter(pos));
                    if (dist <= REACH_SQ && dist < bestDist) {
                        bestDist = dist;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    /** Trzcina, pod którą jest trzcina, a pod nią już nie ma trzciny (czyli podstawa). */
    private boolean isSecondLevelCane(MinecraftClient client, BlockPos pos) {
        return client.world.getBlockState(pos).isOf(Blocks.SUGAR_CANE)
                && client.world.getBlockState(pos.down()).isOf(Blocks.SUGAR_CANE)
                && !client.world.getBlockState(pos.down(2)).isOf(Blocks.SUGAR_CANE);
    }
}
