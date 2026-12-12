package com.ironstar.armada.block;

import com.ironstar.armada.physics.PhysicalBlock;
import com.ironstar.armada.physics.PhysicsManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 物理アセンブラー。
 *
 * <p>設置すると、そのブロック 1 個が物理化され、アセンブラー本体も
 * 物理ボディと一緒に動く。たたくと力が加わって転がる。</p>
 *
 * <p>{@link #FACING} は<b>見た目の向き</b>（水平 4 方向）を表す。
 * 物理エンジンに渡す「上方向」は常にワールドの上（{@link Direction#UP}）で、
 * 設置面の向きとは独立している。これにより、どの面に置いても
 * ブロックは正立したまま物理化される。</p>
 */
public class PhysicsAssemblerBlock extends Block {

    /**
     * 見た目の向き（水平 4 方向）。
     * 設置面と視線から決まり、モデルの回転に使われる。
     */
    public static final DirectionProperty FACING =
            DirectionProperty.create("facing", Direction.Plane.HORIZONTAL);

    // ---- 見た目（参考画像に寄せた「フレーム構造」）----
    // 底面ベース + 四隅の柱 + 上面フレーム
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 2, 16),        // 底面ベース（薄い）
            Block.box(0, 2, 0, 2, 14, 2),         // 柱（北西）
            Block.box(14, 2, 0, 16, 14, 2),       // 柱（北東）
            Block.box(0, 2, 14, 2, 14, 16),       // 柱（南西）
            Block.box(14, 2, 14, 16, 14, 16),     // 柱（南東）
            Block.box(0, 14, 0, 16, 16, 3),       // 上面フレーム（北）
            Block.box(0, 14, 13, 16, 16, 16),     // 上面フレーム（南）
            Block.box(0, 14, 3, 3, 16, 13),       // 上面フレーム（西）
            Block.box(13, 14, 3, 16, 16, 13)      // 上面フレーム（東）
    );

    public PhysicsAssemblerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /**
     * 設置時の見た目の向きを決める。
     *
     * <p>「どの面に置いたか」と「プレイヤーの視線」から水平 4 方向を選ぶ。
     * 横の面に置いた場合はその面の方向、上面・下面は視線方向を使う。</p>
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clickedFace = context.getClickedFace();
        Player player = context.getPlayer();

        if (clickedFace.getAxis().isHorizontal()) {
            return defaultBlockState().setValue(FACING, clickedFace.getOpposite());
        }
        if (player != null) {
            return defaultBlockState().setValue(FACING, player.getDirection().getOpposite());
        }
        return defaultBlockState();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                               CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                        CollisionContext context) {
        return SHAPE;
    }

    /** 右クリックで物理化する。 */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        // 見た目の向き（モデル用）と、物理の上方向（常に UP）を分けて扱う
        Direction visualFacing = state.getValue(FACING);

        // 先にブロックを消してから物理化する
        serverLevel.removeBlock(pos, false);

        PhysicalBlock physicalBlock =
                PhysicsManager.get().addBlock(serverLevel, pos, Direction.UP, visualFacing);
        if (physicalBlock != null) {
            // 少しだけ上向きの力を与えて「浮き上がってから落ちる」動きにする
            physicalBlock.applyImpulse(0.0, 0.3, 0.0);
        } else {
            // 物理が使えない環境ではブロックを戻す
            serverLevel.setBlockAndUpdate(pos, state);
        }
        return InteractionResult.CONSUME;
    }

    /** たたくと力を加える。 */
    public void hitBlockState(Level level, BlockPos pos, BlockState state, Player player) {
        if (level.isClientSide) {
            return;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        PhysicalBlock block = PhysicsManager.get().findByOrigin(serverLevel, pos);
        if (block != null) {
            net.minecraft.world.phys.Vec3 look = player.getLookAngle();
            net.minecraft.world.phys.Vec3 force =
                    new net.minecraft.world.phys.Vec3(look.x, look.y + 0.2, look.z).normalize();
            PhysicsManager.get().hit(block, force, 6.0f);
        }
    }
}
