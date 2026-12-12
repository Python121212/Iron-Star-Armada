package com.ironstar.armada.entity;

import com.ironstar.armada.physics.PhysicalBlock;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 物理化されたブロックを表示するエンティティ。
 *
 * <p>サーバー側では {@link #applyServerState(double, double, double, double[])} で
 * 物理位置・回転を受け取り、クライアントへ同期する。
 * クライアント側ではその位置にブロックを描画する。</p>
 *
 * <p><b>重要:</b> このクラスは Jolt の型（{@code com.github.stephengold.joltjni.*}）を
 * 一切参照してはいけない。また、このクラス自身の {@link #tick()} で
 * 物理状態を読みに行ってもいけない（サーバー tick と競合するため）。
 * 物理状態は {@code PhysicsManager.tick()} からのみ書き込まれる。</p>
 */
public class PhysicsBlockEntity extends Entity {

    /** 表示するブロックの種類。 */
    public static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.INT);

    /** ブロックの上面の向き（Direction の 3D データ値）。 */
    public static final EntityDataAccessor<Integer> DATA_FACING =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.INT);

    /** assembler を表す kind 値。 */
    public static final int KIND_ASSEMBLER = 0;

    /** サーバー側で紐づく物理ブロック。クライアントでは null。 */
    private PhysicalBlock physicalBlock;

    /**
     * クライアント側の回転（Jolt のクォータニオンを [x,y,z,w] で持つ）。
     * サーバーから同期される。
     */
    private double[] syncedRotation = new double[]{0.0, 0.0, 0.0, 1.0};

    public PhysicsBlockEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    /**
     * 新しい物理ブロック用のエンティティを作る（サーバー側でのみ呼ばれる）。
     */
    public static PhysicsBlockEntity create(EntityType<PhysicsBlockEntity> type, Level level,
                                            PhysicalBlock physicalBlock, Direction visualFacing) {
        PhysicsBlockEntity entity = new PhysicsBlockEntity(type, level);
        entity.physicalBlock = physicalBlock;
        entity.entityData.set(DATA_KIND, KIND_ASSEMBLER);
        entity.entityData.set(DATA_FACING, visualFacing.get3DDataValue());
        return entity;
    }

    /** 紐づく物理ブロック（サーバー側のみ）。 */
    public PhysicalBlock getPhysicalBlock() {
        return physicalBlock;
    }

    public int getKind() {
        return entityData.get(DATA_KIND);
    }

    public Direction getFacing() {
        return Direction.from3DDataValue(entityData.get(DATA_FACING));
    }

    /** クライアント側の同期回転（[x,y,z,w]）。 */
    public double[] getSyncedRotation() {
        return syncedRotation;
    }

    /**
     * サーバー側からの物理状態の反映。{@code PhysicsManager.tick()} だけが呼ぶ。
     *
     * @param x     中心 X
     * @param y     中心 Y
     * @param z     中心 Z
     * @param quat  回転クォータニオン [x,y,z,w]
     */
    public void applyServerState(double x, double y, double z, double[] quat) {
        setPos(x, y, z);
        this.syncedRotation = quat;
    }

    @Override
    public void tick() {
        super.tick();
        // ここでは物理状態を読みに行かない。
        // （サーバー tick との競合を避けるため、状態は PhysicManager が push する）
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_KIND, KIND_ASSEMBLER);
        this.entityData.define(DATA_FACING, Direction.NORTH.get3DDataValue());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Kind")) {
            entityData.set(DATA_KIND, tag.getInt("Kind"));
        }
        if (tag.contains("Facing")) {
            entityData.set(DATA_FACING, tag.getInt("Facing"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Kind", getKind());
        tag.putInt("Facing", entityData.get(DATA_FACING));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        return distanceSqr < 256.0 * 256.0;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    /** 描画用の中心位置（エンティティ位置そのもの）。 */
    public Vec3 center() {
        return new Vec3(getX(), getY(), getZ());
    }
}
