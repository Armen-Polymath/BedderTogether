package io.github.beddertogether.client;

import io.github.beddertogether.connection.BedConnection;
import io.github.beddertogether.connection.BedConnections;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class SleepPose {
    public static final float DURATION_TICKS = 8; // 400 ms at normal tick rate; pause respects game time.
    private static final Map<LivingEntity, Transition> TRANSITIONS = new WeakHashMap<>();
    private record Transition(Level level, UUID pair, BlockPos head, float start) {}
    public record Sample(BedConnection connection, BlockPos head, float progress) {
        public float roll() { return (connection.isLeft(head) ? 1 : -1) * progress * (float) (Math.PI / 2); }
    }

    private SleepPose() {}
    public static void clear() { TRANSITIONS.clear(); }

    public static Sample sample(LivingEntity entity, float partialTick) {
        if (!(entity instanceof Player) || !entity.isAlive() || !entity.isSleeping()) {
            TRANSITIONS.remove(entity);
            return null;
        }
        BlockPos head = entity.getSleepingPos().orElse(null);
        BedConnection connection = head == null ? null : BedConnections.connected(entity.level(), head);
        if (connection == null) {
            TRANSITIONS.remove(entity);
            return null;
        }
        float now = entity.tickCount + partialTick;
        Transition previous = TRANSITIONS.get(entity);
        if (previous == null || previous.level != entity.level() || !previous.pair.equals(connection.id()) || !previous.head.equals(head)) {
            previous = new Transition(entity.level(), connection.id(), head, now);
            TRANSITIONS.put(entity, previous);
        }
        float t = Math.clamp((now - previous.start) / DURATION_TICKS, 0, 1);
        return new Sample(connection, head, t * t * (3 - 2 * t));
    }

    /** Supine local Y is the longitudinal axis after vanilla's sleeping rotations. */
    public static float lift(float roll) {
        float progress = Math.abs(roll) / (float) (Math.PI / 2);
        return 0.109375F * progress + 0.234375F * ((float) (Math.abs(Math.sin(roll)) + Math.abs(Math.cos(roll))) - 1);
    }

    public static Quaternionf cameraRotation(Direction facing, Direction inward) {
        // Camera local -Z looks inward; screen-up follows the head-to-foot axis toward the pillow.
        int rightY = facing.getStepX() * inward.getStepZ() - facing.getStepZ() * inward.getStepX();
        return new Quaternionf().setFromNormalized(new Matrix3f(
                0, rightY, 0,
                facing.getStepX(), 0, facing.getStepZ(),
                -inward.getStepX(), 0, -inward.getStepZ()));
    }

    public static Vec3 eyePosition(Sample sample, float scale) {
        Direction facing = sample.connection.facing(), inward = sample.connection.inward(sample.head);
        return new Vec3(sample.head.getX() + 0.5 + facing.getStepX() * 0.10 * scale + inward.getStepX() * 0.24 * scale,
                sample.head.getY() + 0.5625 + 0.234375 * scale,
                sample.head.getZ() + 0.5 + facing.getStepZ() * 0.10 * scale + inward.getStepZ() * 0.24 * scale);
    }
}
