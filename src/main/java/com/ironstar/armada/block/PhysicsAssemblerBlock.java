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
 * <p>設置の向きは「置いた面」と「プレイヤーの視線」に応じて決まる。</p>
 */
public class PhysicsAssemblerBlock extends Block {

    /**
     * 上面の向き。水平 4 方向（N/E/S/W）のみ使用する。
     * 設置面と視線から向きが決まる。
     */
    public static final DirectionProperty FACING =
            DirectionProperty.create("facing", Direction.Plane.HORIZONTAL);

    // 見た目: ベース（下）＋左右のフレーム＋上部の柱
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 3, 16),      // ベース
            Block.box(2, 3, 2, 5, 15, 5),       // 柱 1
            Block.box(2, 3, 11, 5, 15, 14),     // 柱 2
            Block.box(11, 3, 2, 14, 15, 5),     // 柱 3
            Block.box(11, 3, 11, 14, 15, 14),   // 柱 4
            Block.box(2, 11, 2, 14, 15, 14)     // 上板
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
     * 設置時の向きを決める。
     *
     * <p>「どの面に置いたか」と「プレイヤーの視線」から上面方向を決める。
     * 横の面に置いた場合はその面の方向を、上面・下面は視点方向を使う。</p>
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
        Direction facing = state.getValue(FACING);

        // 先にブロックを消してから物理化する（クライアント側の表示が
        // 「ブロック → エンティティ」の順で切り替わるようにする）
        serverLevel.removeBlock(pos, false);

        PhysicalBlock physicalBlock = PhysicsManager.get().addBlock(serverLevel, pos, facing);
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
            return;
        }
        // 物理化されていない場合は何もしない（通常の破壊）
    }
}
