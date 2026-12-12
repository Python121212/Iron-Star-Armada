package com.ironstar.armada.client;

import com.ironstar.armada.entity.PhysicsBlockEntity;
import com.ironstar.armada.registry.ModRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 物理化されたブロックを描画する。
 *
 * <p>エンティティの位置に、対応するブロック（アセンブラー）を描画する。
 * 回転はエンティティの yaw/pitch に反映されているので、それを使う。</p>
 */
public class PhysicsBlockRenderer extends EntityRenderer<PhysicsBlockEntity> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("textures/misc/white.png");

    private final BlockRenderDispatcher blockRenderer;

    public PhysicsBlockRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.5f;
    }

    @Override
    public void render(PhysicsBlockEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        BlockState state = ModRegistry.PHYSICS_ASSEMBLER.get().defaultBlockState();

        poseStack.pushPose();

        // ブロックの中心をエンティティ位置に合わせる
        // （ブロックモデルは 0..1 のローカル座標なので中心へ移動する）
        poseStack.translate(-0.5, -0.5, -0.5);

        // 向きを反映
        Direction facing = entity.getFacing();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getXRot()));
        poseStack.translate(-0.5, -0.5, -0.5);

        blockRenderer.renderSingleBlock(state, poseStack, buffer, packedLight,
                OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(PhysicsBlockEntity entity) {
        return TEXTURE;
    }
}
