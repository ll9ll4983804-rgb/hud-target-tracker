package com.hudtargettracker;

import java.util.Comparator;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Displays information about the nearest visible-in-world player without changing aim or input. */
public final class HudTargetTrackerMod implements ClientModInitializer {
    private static final String MOD_ID = "hudtargettracker";
    private static final double MAX_RANGE = 32.0;

    @Override
    public void onInitializeClient() {
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "target_hud"),
                HudTargetTrackerMod::renderTargetHud
        );
    }

    private static void renderTargetHud(GuiGraphicsExtractor graphics,
                                        net.minecraft.client.DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer self = client.player;
        if (self == null || client.level == null || client.gui.screen() != null) {
            return;
        }

        Player target = client.level.players().stream()
                .filter(player -> player != self && player.isAlive() && !player.isSpectator())
                .filter(player -> self.distanceTo(player) <= MAX_RANGE)
                .min(Comparator.comparingDouble(self::distanceTo))
                .orElse(null);
        if (target == null) {
            return;
        }

        double distance = self.distanceTo(target);
        String heldItem = shortItemName(target.getItemBySlot(EquipmentSlot.MAINHAND));
        String[] lines = {
                "Player: " + target.getName().getString(),
                String.format("Distance: %.1f m", distance),
                String.format("Health: %.1f / %.1f", target.getHealth(), target.getMaxHealth()),
                "Armor: " + target.getArmorValue() + " | Hand: " + heldItem
        };

        Minecraft mc = Minecraft.getInstance();
        int padding = 6;
        int lineHeight = mc.font.lineHeight + 2;
        int textWidth = 0;
        for (String line : lines) {
            textWidth = Math.max(textWidth, mc.font.width(line));
        }

        int width = textWidth + padding * 2;
        int height = lines.length * lineHeight + padding * 2;
        int x = (graphics.guiWidth() - width) / 2;
        int y = 8;

        graphics.fill(x, y, x + width, y + height, 0x90000000);
        graphics.fill(x, y, x + width, y + 1, 0xFF3A3A3A);
        graphics.fill(x, y + height - 1, x + width, y + height, 0xFF3A3A3A);
        graphics.fill(x, y, x + 1, y + height, 0xFF3A3A3A);
        graphics.fill(x + width - 1, y, x + width, y + height, 0xFF3A3A3A);

        for (int i = 0; i < lines.length; i++) {
            int color = i == 0 ? 0xFFFFD54F : 0xFFFFFFFF;
            graphics.text(mc.font, lines[i], x + padding, y + padding + i * lineHeight, color, true);
        }
    }

    private static String shortItemName(ItemStack stack) {
        return stack.isEmpty() ? "Empty" : stack.getHoverName().getString();
    }
}
