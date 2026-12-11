package net.yourmod.module.modules.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public class CombatSuite {

    private static final Minecraft MC = Minecraft.getInstance();

    // مفاتيح تحكم مستقلة (تفعيل/إيقاف كل ميزة بزر مختلف لتفادي التعارض)
    private int reachKey = GLFW.GLFW_KEY_R;
    private int maceAuraKey = GLFW.GLFW_KEY_M;
    private int aimbotKey = GLFW.GLFW_KEY_V;

    private boolean prevReachDown = false;
    private boolean prevMaceDown = false;
    private boolean prevAimbotDown = false;

    // حالة كل ميزة (قفل/فك أو تشغيل/إيقاف)
    private boolean reachEnabled = false;
    private boolean maceAuraEnabled = false;
    private boolean aimbotEnabled = false;

    // إعدادات Reach (الافتراضي 3.5 بلوكات، ويمكن رفعها يدوياً)
    private float reachDistance = 3.5f;

    // إعدادات MaceAura
    private float maceRadius = 4.0f;
    private float maceHeight = 12.0f;
    private boolean requireMaceItem = true;
    private boolean maceTriggerOnClick = true;
    private boolean maceJumped = false;
    private LivingEntity maceTarget = null;

    // إعدادات Aimbot
    private float aimRadius = 4.0f; // يمكن رفعها مثل 5.0f لالتقاط أوسع
    private float aimFov = 90.0f;
    private float aimSmoothSpeed = 12.0f; // سرعة الدوران التدريجية
    private boolean aimUseRaycast = true;
    private boolean aimTargetPlayersOnly = true;
    private LivingEntity aimTarget = null;

    // استدعِ هذه الدالة في كل Tick من العميل
    public void onClientTick() {
        if (MC.player == null || MC.level == null || MC.screen != null) {
            return;
        }

        handleKeyToggles();

        if (reachEnabled) {
            updateReach();
        }

        if (aimbotEnabled) {
            updateAimbot();
        } else {
            aimTarget = null;
        }

        if (maceAuraEnabled) {
            updateMaceAura();
        } else {
            maceTarget = null;
            maceJumped = false;
        }
    }

    // تبديل كل ميزة بزرها الخاص
    private void handleKeyToggles() {
        boolean reachDown = isKeyPressed(reachKey);
        if (reachDown && !prevReachDown) {
            reachEnabled = !reachEnabled;
        }
        prevReachDown = reachDown;

        boolean maceDown = isKeyPressed(maceAuraKey);
        if (maceDown && !prevMaceDown) {
            maceAuraEnabled = !maceAuraEnabled;
            if (!maceAuraEnabled) {
                maceJumped = false;
            }
        }
        prevMaceDown = maceDown;

        boolean aimDown = isKeyPressed(aimbotKey);
        if (aimDown && !prevAimbotDown) {
            aimbotEnabled = !aimbotEnabled;
        }
        prevAimbotDown = aimDown;
    }

    private boolean isKeyPressed(int keyCode) {
        if (keyCode <= 0 || MC.getWindow() == null) {
            return false;
        }
        return GLFW.glfwGetKey(MC.getWindow().getWindow(), keyCode) == GLFW.GLFW_PRESS;
    }

    // --- 1. REACH ---
    private void updateReach() {
        // اربط reachDistance بنقطة تطبيق الوصول/الضرب في مشروعك أو Mixin
    }

    public float getActiveReach() {
        return reachEnabled ? reachDistance : 3.0f;
    }

    // --- 2. MACE AURA ---
    private void updateMaceAura() {
        if (requireMaceItem && !MC.player.getMainHandItem().is(Items.MACE)) {
            maceJumped = false;
            return;
        }

        if (MC.player.getAttackStrengthScale(0.0f) < 1.0f) {
            return;
        }

        maceTarget = findNearestLivingTarget(maceRadius, aimTargetPlayersOnly, false);
        if (maceTarget == null || !maceTarget.isAlive() || maceTarget.isRemoved()) {
            maceJumped = false;
            return;
        }

        if (!maceJumped) {
            if (maceTriggerOnClick && !MC.options.keyAttack.isDown()) {
                return;
            }

            Vec3 currentPos = MC.player.position();
            int steps = Math.max(1, Math.round((float) Math.ceil(Math.abs(maceHeight / 10.0f))));
            for (int i = 0; i < steps; i++) {
                MC.player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(false, false));
            }

            MC.player.connection.send(new ServerboundMovePlayerPacket.Pos(
                    currentPos.x, currentPos.y + maceHeight, currentPos.z, false, false
            ));
            maceJumped = true;
        } else {
            Vec3 currentPos = MC.player.position();
            int steps = Math.max(1, Math.round((float) Math.ceil(Math.abs(maceHeight / 10.0f))));
            for (int i = 0; i < steps; i++) {
                MC.player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(false, false));
            }

            MC.player.connection.send(new ServerboundMovePlayerPacket.Pos(
                    currentPos.x, currentPos.y, currentPos.z, false, false
            ));

            if (maceTarget.isAlive() && !maceTarget.isRemoved()) {
                MC.gameMode.attack(MC.player, maceTarget);
                MC.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            }
            maceJumped = false;
        }
    }

    // --- 3. AIMBOT ---
    private void updateAimbot() {
        aimTarget = findNearestLivingTarget(aimRadius, aimTargetPlayersOnly, aimUseRaycast);
        if (aimTarget == null) {
            return;
        }

        Vec3 eyePos = MC.player.getEyePosition(1.0f);
        Vec3 targetPos = aimTarget.getEyePosition(1.0f).subtract(0.0, 0.15, 0.0);
        Vec3 diff = targetPos.subtract(eyePos);

        double horizDist = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
        float targetYaw = (float) (Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0f);
        float targetPitch = (float) (-Math.toDegrees(Math.atan2(diff.y, horizDist)));

        float yawDiff = wrapDegrees(targetYaw - MC.player.getYRot());
        if (Math.abs(yawDiff) > aimFov * 0.5f) {
            return;
        }

        float pitchDiff = wrapDegrees(targetPitch - MC.player.getXRot());
        float nextYaw = MC.player.getYRot() + clamp(yawDiff, -aimSmoothSpeed, aimSmoothSpeed);
        float nextPitch = clamp(MC.player.getXRot() + clamp(pitchDiff, -aimSmoothSpeed, aimSmoothSpeed), -90.0f, 90.0f);

        MC.player.setYRot(nextYaw);
        MC.player.setXRot(nextPitch);
    }

    private LivingEntity findNearestLivingTarget(float maxRange, boolean playersOnly, boolean raycastCheck) {
        LivingEntity best = null;
        double bestDistSqr = maxRange * maxRange;

        for (Entity entity : MC.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (entity == MC.player || !living.isAlive() || living.isRemoved()) continue;
            if (playersOnly && !(entity instanceof Player)) continue;

            double distSqr = MC.player.distanceToSqr(living);
            if (distSqr > bestDistSqr) continue;

            if (raycastCheck && !hasLineOfSight(living)) continue;

            bestDistSqr = distSqr;
            best = living;
        }
        return best;
    }

    private boolean hasLineOfSight(LivingEntity target) {
        Vec3 start = MC.player.getEyePosition(1.0f);
        Vec3 end = target.getEyePosition(1.0f);
        BlockHitResult hit = MC.level.clip(new ClipContext(
                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, MC.player
        ));
        return hit.getType() == HitResult.Type.MISS;
    }

    private float wrapDegrees(float angle) {
        float wrapped = angle % 360.0f;
        if (wrapped >= 180.0f) wrapped -= 360.0f;
        if (wrapped < -180.0f) wrapped += 360.0f;
        return wrapped;
    }

    private float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }

    // دوال لتغيير الأزرار أو القيم بسهولة من أي مكان
    public void setKeys(int reachKey, int maceAuraKey, int aimbotKey) {
        this.reachKey = reachKey;
        this.maceAuraKey = maceAuraKey;
        this.aimbotKey = aimbotKey;
    }

    public void setReachDistance(float distance) {
        this.reachDistance = Math.max(1.0f, distance);
    }

    public void setAimRadius(float radius) {
        this.aimRadius = Math.max(0.5f, radius);
    }
}

