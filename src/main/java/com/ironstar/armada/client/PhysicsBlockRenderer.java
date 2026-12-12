package com.ironstar.armada.client;

import com.ironstar.armada.entity.PhysicsBlockEntity;
import com.ironstar.armada.registry.ModRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 物理化されたブロック（アセンブラー）を描画する。
 *
 * <p>エンティティ位置にブロックモデルを描画し、サーバーから同期された
 * クォータニオンで回転させる。</p>
 */
public class PhysicsBlockRenderer extends EntityRenderer<PhysicsBlockEntity> {

    /** 影の描画に使うテクスチャ（バニラの既存テクスチャ）。 */
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("minecraft", "textures/block/stone.png");

    private final BlockRenderDispatcher blockRenderer;

    public PhysicsBlockRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.5f;
    }

    @Override
    public void render(PhysicsBlockEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        BlockState state = assemblerState(entity);

        double[] q = entity.getSyncedRotation();

        poseStack.pushPose();

        // ブロックモデルは (0,0,0)-(1,1,1) のローカル座標。
        // ブロックの中心をエンティティ位置に合わせる。
        poseStack.translate(-0.5, -0.5, -0.5);

        // 回転はブロック中心を軸に適用する
        poseStack.translate(0.5, 0.5, 0.5);
        applyQuaternion(poseStack, q);
        poseStack.translate(-0.5, -0.5, -0.5);

        blockRenderer.renderSingleBlock(state, poseStack, buffer, packedLight,
                OverlayTexture.NO_OVERLAY);

        poseStack.popPose();

        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    /** 見た目の向き（FACING）を反映した BlockState を返す。 */
    private static BlockState assemblerState(PhysicsBlockEntity entity) {
        BlockState base = ModRegistry.PHYSICS_ASSEMBLER.get().defaultBlockState();
        Direction facing = entity.getFacing();
        if (base.hasProperty(com.ironstar.armada.block.PhysicsAssemblerBlock.FACING)) {
            return base.setValue(com.ironstar.armada.block.PhysicsAssemblerBlock.FACING, facing);
        }
        return base;
    }

    /**
     * クォータニオン [x,y,z,w] を PoseStack に適用する。
     */
    private static void applyQuaternion(PoseStack poseStack, double[] q) {
        if (q == null || q.length < 4) {
            return;
        }
        float x = (float) q[0];
        float y = (float) q[1];
        float z = (float) q[2];
        float w = (float) q[3];

        float len = (float) Math.sqrt(x * x + y * y + z * z + w * w);
        if (len < 1e-6f) {
            return;
        }
        x /= len;
        y /= len;
        z /= len;
        w /= len;

        poseStack.mulPose(new org.joml.Quaternionf(x, y, z, w));
    }

    @Override
    public ResourceLocation getTextureLocation(PhysicsBlockEntity entity) {
        return TEXTURE;
    }
}
