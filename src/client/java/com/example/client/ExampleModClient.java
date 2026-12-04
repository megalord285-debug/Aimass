package com.example.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class ExampleModClient implements ClientModInitializer {

    private static final double RANGE = 3.2;
    private static final float FOV = 160f;
    private static final float ROTATION_SPEED = 1500f; // degrees per second
    private static final boolean TARGET_PLAYERS = true;
    private static final boolean TARGET_MOBS = true;

    private static boolean enabled = false;
    private static KeyMapping toggleKey;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.aimassist.toggle",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_J,
                KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try {
                onTick(mc);
            } catch (Throwable ignored) {
                // never crash the game
            }
        });
    }

    private void onTick(Minecraft mc) {
        while (toggleKey.consumeClick()) {
            enabled = !enabled; // silent toggle
        }

        if (!enabled || mc.player == null || mc.level == null) return;
        if (mc.screen != null) return;

        Player self = mc.player;
        Vec3 eyes = self.getEyePosition();

        Vec3 bestCenter = null;
        float bestAngle = Float.MAX_VALUE;

        AABB area = self.getBoundingBox().inflate(RANGE + 1.0);
        List<Entity> nearby = mc.level.getEntities(self, area, e -> e instanceof LivingEntity);

        for (Entity e : nearby) {
            LivingEntity living = (LivingEntity) e;
            if (!living.isAlive() || living.isSpectator() || living.isInvisible()) continue;
            if (e instanceof ArmorStand) continue;
            if (e instanceof Player && !TARGET_PLAYERS) continue;
            if (!(e instanceof Player) && !TARGET_MOBS) continue;

            AABB box = e.getBoundingBox();

            // range: distance from eyes to the closest point of the hitbox
            if (distanceToBox(box, eyes) > RANGE) continue;
            if (!self.hasLineOfSight(e)) continue;

            // aim: exact center of the hitbox
            Vec3 center = box.getCenter();

            float[] rot = rotationTo(eyes, center);
            float diffYaw = Math.abs(Mth.wrapDegrees(rot[0] - self.getYRot()));
            float diffPitch = Math.abs(rot[1] - self.getXRot());
            float angle = (float) Math.sqrt(diffYaw * diffYaw + diffPitch * diffPitch);

            if (angle > FOV) continue;
            if (angle < bestAngle) {
                bestAngle = angle;
                bestCenter = center;
            }
        }

        if (bestCenter == null) return;

        float[] rot = rotationTo(eyes, bestCenter);
        float dYaw = Mth.wrapDegrees(rot[0] - self.getYRot());
        float dPitch = rot[1] - self.getXRot();

        float maxStep = ROTATION_SPEED / 20f;
        float stepYaw = Mth.clamp(dYaw, -maxStep, maxStep);
        float stepPitch = Mth.clamp(dPitch, -maxStep, maxStep);

        self.setYRot(self.getYRot() + stepYaw);
        self.setXRot(Mth.clamp(self.getXRot() + stepPitch, -90f, 90f));
    }

    private static double distanceToBox(AABB box, Vec3 p) {
        double x = Mth.clamp(p.x, box.minX, box.maxX);
        double y = Mth.clamp(p.y, box.minY, box.maxY);
        double z = Mth.clamp(p.z, box.minZ, box.maxZ);
        double dx = p.x - x;
        double dy = p.y - y;
        double dz = p.z - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static float[] rotationTo(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horiz));
        return new float[]{yaw, pitch};
    }
			}
