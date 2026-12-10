package io.github.beddertogether.test;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.beddertogether.client.SleepingRenderState;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Pose;
import org.joml.Vector3f;

final class SleepingArmPoseTest {
    private SleepingArmPoseTest() {}

    static void verify(EntityModelSet models) {
        for (boolean slim : new boolean[]{true, false}) {
            var skinLayer = slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER;
            var armorLayer = slim ? ModelLayers.PLAYER_SLIM_ARMOR.chest() : ModelLayers.PLAYER_ARMOR.chest();
            verifyModel(new PlayerModel(models.bakeLayer(skinLayer), slim), slim, false);
            verifyModel(new PlayerModel(models.bakeLayer(armorLayer), slim), slim, true);
        }
    }

    private static void verifyModel(PlayerModel model, boolean slim, boolean armor) {
        var state = new AvatarRenderState();
        var sleeping = (SleepingRenderState) state;
        model.setupAnim(state);
        var awakeLeft = model.leftArm.storePose();
        var awakeRight = model.rightArm.storePose();

        for (int side : new int[]{1, -1}) {
            state.pose = Pose.SLEEPING;
            sleeping.beddertogether$roll(side * (float) (Math.PI / 2));
            model.setupAnim(state);
            ModelPart lower = side > 0 ? model.leftArm : model.rightArm;
            ModelPart upper = side > 0 ? model.rightArm : model.leftArm;
            String label = (slim ? "slim" : "classic") + (armor ? " chestplate" : " skin") + " on roll side " + side;

            if (Math.abs(upper.x - upper.getInitialPose().x()) > 1 || Math.abs(upper.z - upper.getInitialPose().z()) > 1)
                throw new AssertionError(label + ": upper arm moved away from its shoulder, pivot x=" + upper.x + ", z=" + upper.z);

            // The arm must leave the shoulder at torso depth and bend forward toward its cuff.
            PoseStack positions = new PoseStack();
            lower.translateAndRotate(positions);
            var matrix = positions.last().pose();
            float armCenterX = side * (slim && !armor ? 0.5F : 1);
            Vector3f shoulder = matrix.transformPosition(armCenterX / 16, 0, 0, new Vector3f());
            Vector3f cuff = matrix.transformPosition(armCenterX / 16, 9.0F / 16, 0, new Vector3f());
            if (shoulder.z < -2.0F / 16 || cuff.z > shoulder.z - 1.0F / 16)
                throw new AssertionError(label + ": lower arm did not bend forward from an attached shoulder");

            // At full roll the mattress-facing edge of the arm is measured along model X.
            lower.getExtentsForGui(new PoseStack(), point -> {
                if (side * point.x() > (armor ? 5.25F : 4.5F) / 16)
                    throw new AssertionError(label + ": lower arm extends significantly below the torso");
            });
        }

        state.pose = Pose.STANDING;
        sleeping.beddertogether$roll(0);
        model.setupAnim(state);
        if (!awakeLeft.equals(model.leftArm.storePose()) || !awakeRight.equals(model.rightArm.storePose()))
            throw new AssertionError("Sleeping pose carried over to a standing player");
    }
}
