package com.hudtargettracker;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class HudTargetTrackerMod implements ClientModInitializer {

    private static final double MAX_RANGE = 32.0;

    @Override
    public void onInitializeClient() {
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> renderTargetHud(drawContext));
    }

    private void renderTargetHud(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null || client.options.hudHidden) {
            return;
        }

        PlayerEntity target = findTargetPlayer(client, client.player);
        if (target == null) {
            return;
        }

        double distance = client.player.distanceTo(target);
        float health = target.getHealth();
        float maxHealth = target.getMaxHealth();
        int armorPoints = target.getArmor();
        String mainHand = getShortItemName(target.getEquippedStack(EquipmentSlot.MAINHAND));

        List<String> lines = new ArrayList<>();
        lines.add("اللاعب: " + target.getName().getString());
        lines.add(String.format("المسافة: %.1fm", distance));
        lines.add(String.format("الصحة: %.1f / %.1f", health, maxHealth));
        lines.add("الدروع: " + armorPoints + " | اليد: " + mainHand);

        TextRenderer textRenderer = client.textRenderer;
        int padding = 6;
        int lineHeight = textRenderer.fontHeight + 2;
        int boxWidth = 0;

        for (String line : lines) {
            boxWidth = Math.max(boxWidth, textRenderer.getWidth(line));
        }

        int totalWidth = boxWidth + padding * 2;
        int totalHeight = lines.size() * lineHeight + padding * 2;

        // لائحة صغيرة في أعلى وسط الشاشة
        int x = (context.getScaledWindowWidth() - totalWidth) / 2;
        int y = 8;

        context.fill(x, y, x + totalWidth, y + totalHeight, 0x90000000);
        context.drawBorder(x, y, totalWidth, totalHeight, 0xFF3A3A3A);

        int textY = y + padding;
        for (int i = 0; i < lines.size(); i++) {
            int color = (i == 0) ? 0xFFFFD54F : 0xFFFFFFFF;
            context.drawText(textRenderer, lines.get(i), x + padding, textY, color, true);
            textY += lineHeight;
        }
    }

    private PlayerEntity findTargetPlayer(MinecraftClient client, ClientPlayerEntity self) {
        // أولوية للاعب المؤشَّر عليه مباشرة بالكروس هير
        if (client.crosshairTarget != null && client.crosshairTarget.getType() == HitResult.Type.ENTITY) {
            Entity hitEntity = ((EntityHitResult) client.crosshairTarget).getEntity();
            if (hitEntity instanceof PlayerEntity player && player != self && player.isAlive()) {
                return player;
            }
        }

        // بديل: أقرب لاعب آخر ضمن المدى المحدد
        return client.world.getPlayers().stream()
                .filter(p -> p != self && p.isAlive() && !p.isSpectator())
                .filter(p -> self.distanceTo(p) <= MAX_RANGE)
                .min(Comparator.comparingDouble(self::distanceTo))
                .orElse(null);
    }

    private String getShortItemName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "فارغ";
        }
        return stack.getName().getString();
    }
}
