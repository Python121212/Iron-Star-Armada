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
 * <p>サーバー側では毎 tick {@link PhysicalBlock} の位置・回転を読み取って
 * 自分の位置と向きに反映する。クライアント側ではその位置にブロックを描画する。</p>
 *
 * <p><b>重要:</b> このクラスは Jolt の型（{@code com.github.stephengold.joltjni.*}）を
 * 一切参照してはいけない。エンティティはクライアント側でも生成・tick されるため、
 * ここで Jolt の型に触れると、ネイティブが初期化されていない環境で
 * クラス解決に失敗して起動時例外になる。Jolt とのやり取りは
 * {@link PhysicalBlock} のメソッド越しに行い、必要な値は double 配列で受け取る。</p>
 */
public class PhysicsBlockEntity extends Entity {

    /** 表示するブロックの種類。数値はクライアントと同期される。 */
    public static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.INT);

    /** ブロックの上面の向き（Direction の 3D データ値）。 */
    public static final EntityDataAccessor<Integer> DATA_FACING =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.INT);

    /** assembler を表す kind 値。 */
    public static final int KIND_ASSEMBLER = 0;

    /** サーバー側で紐づく物理ブロック。クライアントでは null。 */
    private PhysicalBlock physicalBlock;

    public PhysicsBlockEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public static PhysicsBlockEntity create(EntityType<PhysicsBlockEntity> type, Level level,
                                            PhysicalBlock physicalBlock, Direction up) {
        PhysicsBlockEntity entity = new PhysicsBlockEntity(type, level);
        entity.physicalBlock = physicalBlock;
        entity.entityData.set(DATA_KIND, KIND_ASSEMBLER);
        entity.entityData.set(DATA_FACING, up.get3DDataValue());

        Vec3 p = physicalBlock.position();
        entity.setPos(p.x, p.y, p.z);
        return entity;
    }

    public PhysicalBlock getPhysicalBlock() {
        return physicalBlock;
    }

    public int getKind() {
        return entityData.get(DATA_KIND);
    }

    public Direction getFacing() {
        return Direction.from3DDataValue(entityData.get(DATA_FACING));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && physicalBlock != null) {
            // 物理的な位置をエンティティ位置へ反映（毎 tick）
            Vec3 p = physicalBlock.position();
            setPos(p.x, p.y, p.z);

            // 回転は「上面がどの方向を向いているか」から yaw/pitch を近似する。
            // Jolt の型を直接触らないよう、double[3] で受け取る。
            double[] up = physicalBlock.upVector();
            applyUpVector(up[0], up[1], up[2]);
        }
    }

    /**
     * ローカル上方向のベクトルから yaw/pitch を近似計算する。
     */
    private void applyUpVector(double upX, double upY, double upZ) {
        double yaw = Math.toDegrees(Math.atan2(upX, upZ));
        double pitch = Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, upY))));
        setYRot((float) yaw);
        setXRot((float) pitch);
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

    /**
     * 物理ブロックはサーバー側の物理状態と結びついているため、
     * チャンク保存時には復元できない。保存しない（消える）ようにする。
     */
    @Override
    public boolean saveAsPassenger(CompoundTag tag) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        return distanceSqr < 256.0 * 256.0;
    }

    @Override
    public boolean isPickable() {
        return true;
    }
}
