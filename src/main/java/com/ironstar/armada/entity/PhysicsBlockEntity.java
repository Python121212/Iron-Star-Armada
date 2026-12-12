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
 *
 * <p>位置はエンティティの通常の {@code setPos} で同期し、
 * 回転は 3 つの float の {@link EntityDataAccessor} で同期する。
 * 回転を通常のフィールドに持つとクライアントへ届かないので注意。</p>
 */
public class PhysicsBlockEntity extends Entity {

    /** 表示するブロックの種類。 */
    public static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.INT);

    /** 見た目の向き（Direction の 3D データ値）。 */
    public static final EntityDataAccessor<Integer> DATA_FACING =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.INT);

    /**
     * 回転クォータニオンの x, y, z 成分。
     * w 成分は符号を除けば x,y,z から求まるので送らない。
     */
    public static final EntityDataAccessor<Float> DATA_QX =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.FLOAT);
    public static final EntityDataAccessor<Float> DATA_QY =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.FLOAT);
    public static final EntityDataAccessor<Float> DATA_QZ =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.FLOAT);
    /** w の符号（+1 / -1）。 */
    public static final EntityDataAccessor<Boolean> DATA_QW_POS =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.BOOLEAN);

    /** assembler を表す kind 値。 */
    public static final int KIND_ASSEMBLER = 0;

    /** サーバー側で紐づく物理ブロック。クライアントでは null。 */
    private PhysicalBlock physicalBlock;

    public PhysicsBlockEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noCulling = true;
        // 物理で動くので、バニラの衝突・押し出しは無効にする
        this.setInvulnerable(true);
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
        // create() は setPos しないので、呼び出し側が初期位置を設定すること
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

    /**
     * クライアント側の同期回転（[x,y,z,w]）。
     *
     * <p>w は x,y,z から復元する。符号は {@link #DATA_QW_POS} で同期している。</p>
     */
    public double[] getSyncedRotation() {
        double x = entityData.get(DATA_QX);
        double y = entityData.get(DATA_QY);
        double z = entityData.get(DATA_QZ);
        double wPos = entityData.get(DATA_QW_POS) ? 1.0 : -1.0;

        double wSq = 1.0 - (x * x + y * y + z * z);
        double w = wSq > 0.0 ? wPos * Math.sqrt(wSq) : 0.0;
        return new double[]{x, y, z, w};
    }

    /**
     * サーバー側からの物理状態の反映。{@code PhysicsManager.tick()} だけが呼ぶ。
     *
     * @param x    中心 X
     * @param y    中心 Y
     * @param z    中心 Z
     * @param quat 回転クォータニオン [x,y,z,w]
     */
    public void applyServerState(double x, double y, double z, double[] quat) {
        setPos(x, y, z);

        if (quat != null && quat.length >= 4) {
            // 正規化してから x,y,z と w の符号を送る
            double len = Math.sqrt(quat[0] * quat[0] + quat[1] * quat[1]
                    + quat[2] * quat[2] + quat[3] * quat[3]);
            if (len > 1e-9) {
                entityData.set(DATA_QX, (float) (quat[0] / len));
                entityData.set(DATA_QY, (float) (quat[1] / len));
                entityData.set(DATA_QZ, (float) (quat[2] / len));
                entityData.set(DATA_QW_POS, quat[3] >= 0.0);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        // ここでは物理状態を読みに行かない。
        // 状態は PhysicsManager が applyServerState() で push する。
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_KIND, KIND_ASSEMBLER);
        this.entityData.define(DATA_FACING, Direction.NORTH.get3DDataValue());
        this.entityData.define(DATA_QX, 0.0f);
        this.entityData.define(DATA_QY, 0.0f);
        this.entityData.define(DATA_QZ, 0.0f);
        this.entityData.define(DATA_QW_POS, true);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Kind")) {
            entityData.set(DATA_KIND, tag.getInt("Kind"));
        }
        if (tag.contains("Facing")) {
            entityData.set(DATA_FACING, tag.getInt("Facing"));
        }
        if (tag.contains("QX")) {
            entityData.set(DATA_QX, tag.getFloat("QX"));
            entityData.set(DATA_QY, tag.getFloat("QY"));
            entityData.set(DATA_QZ, tag.getFloat("QZ"));
            entityData.set(DATA_QW_POS, tag.getBoolean("QWPos"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Kind", getKind());
        tag.putInt("Facing", entityData.get(DATA_FACING));
        tag.putFloat("QX", entityData.get(DATA_QX));
        tag.putFloat("QY", entityData.get(DATA_QY));
        tag.putFloat("QZ", entityData.get(DATA_QZ));
        tag.putBoolean("QWPos", entityData.get(DATA_QW_POS));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        return distanceSqr < 256.0 * 256.0;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    /** エンティティの当たり判定（ブロックと同じ大きさ）。 */
    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return new net.minecraft.world.phys.AABB(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5)
                .move(getX(), getY(), getZ());
    }

    @Override
    protected net.minecraft.world.phys.AABB makeBoundingBox() {
        double half = 0.5;
        return new net.minecraft.world.phys.AABB(
                getX() - half, getY() - half, getZ() - half,
                getX() + half, getY() + half, getZ() + half);
    }

    /** 描画用の中心位置（エンティティ位置そのもの）。 */
    public Vec3 center() {
        return new Vec3(getX(), getY(), getZ());
    }
}
