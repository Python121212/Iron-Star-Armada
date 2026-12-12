package com.ironstar.armada.physics;

import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.BoxShapeSettings;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.StaticCompoundShapeSettings;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/**
 * ワールドの地形を 1 個の静的ボディとして物理ワールドに登録する。
 *
 * <p>物理化したブロックが地形に乗ったり、地形にぶつかって止まったりするために必要。
 * 無限平面 1 枚だけでは地形の凹凸を再現できず、ブロックが地面にめり込む。</p>
 *
 * <p>実装: 指定した中心から一定範囲内の固体ブロックを集め、
 * それぞれを 1 辺 1.0 の箱として {@link StaticCompoundShapeSettings} に詰め込む。
 * Sable がサブレベルを「プロット」で扱うのと同じ発想で、
 * 物理演算に必要な範囲だけを切り出している。</p>
 */
public final class TerrainCollider {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** 一度に取り込む最大ブロック数（暴走防止）。 */
    private static final int MAX_BLOCKS = 20000;

    /** 中心からの水平半径（ブロック）。 */
    private static final int RADIUS = 16;

    /** 中心から下へ見る範囲。 */
    private static final int DEPTH_BELOW = 14;

    /** 中心から上へ見る範囲。 */
    private static final int HEIGHT_ABOVE = 8;

    private TerrainCollider() {
    }

    /**
     * 指定位置の周囲の地形から静的ボディを作り、物理ワールドに登録する。
     *
     * @return 生成した静的ボディの ID。該当ブロックが無ければ -1
     */
    public static int build(ArmadaPhysicsWorld world, ServerLevel level, BlockPos center) {
        StaticCompoundShapeSettings shapes = new StaticCompoundShapeSettings();
        BoxShapeSettings unitBox = new BoxShapeSettings(0.5f, 0.5f, 0.5f);

        int added = 0;
        boolean truncated = false;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        outer:
        for (int dy = -DEPTH_BELOW; dy <= HEIGHT_ABOVE; dy++) {
            int y = center.getY() + dy;
            if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) {
                continue;
            }
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                    cursor.set(center.getX() + dx, y, center.getZ() + dz);
                    if (!isSolidBlock(level.getBlockState(cursor))) {
                        continue;
                    }
                    // 箱はブロック中心に置く（ボディ原点 = center + 0.5）
                    shapes.addShape(dx, dy, dz, unitBox);
                    added++;
                    if (added >= MAX_BLOCKS) {
                        truncated = true;
                        break outer;
                    }
                }
            }
        }

        if (added == 0) {
            LOGGER.warn("[Iron Star Armada] No solid terrain around {}, collider skipped", center);
            return -1;
        }

        BodyCreationSettings bcs = new BodyCreationSettings();
        bcs.setShape(shapes.create().get());
        bcs.setPosition(new RVec3(center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5));
        bcs.setMotionType(EMotionType.Static);
        bcs.setObjectLayer(ArmadaPhysicsWorld.LAYER_STATIC);
        bcs.setFriction(0.8f);
        bcs.setRestitution(0.0f);

        BodyInterface bodyInterface = world.system().getBodyInterface();
        Body body = bodyInterface.createBody(bcs);
        bodyInterface.addBody(body, EActivation.DontActivate);

        LOGGER.info("[Iron Star Armada] Terrain collider: {} blocks around {}{}",
                added, center, truncated ? " (truncated)" : "");
        return body.getId();
    }

    /**
     * 物理的にぶつかる固体ブロックか。
     *
     * <p>{@code state.isSolid()} はブロックの {@code hasCollision} を見るので、
     * 草花・松明など当たり判定の無いブロックは自然に除外される。
     * 水・溶岩も {@code hasCollision=false} なので一緒に弾かれる。</p>
     */
    private static boolean isSolidBlock(BlockState state) {
        if (state.isAir()) {
            return false;
        }
        return state.isSolid();
    }
}
