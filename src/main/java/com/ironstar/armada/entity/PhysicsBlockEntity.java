package com.ironstar.armada.entity;

import com.ironstar.armada.physics.PhysicalBlock;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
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
 */
public class PhysicsBlockEntity extends Entity {

    /** 表示するブロックの種類。数値はクライアントと同期される。 */
    public static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.INT);

    // ブロックの上面の向き（FACING の enum ordinal）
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
        entity.entityData.set(DATA_FACING, up.ordinal());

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
            // 回転も反映（yaw/pitch への近似）
            com.github.stephengold.joltjni.Quat q = physicalBlock.rotation();
            updateRotationFromQuat(q);
        }
    }

    /**
     * Jolt のクォータニオンから Minecraft の yaw/pitch を近似計算する。
     * （完全な 3 軸回転は Minecraft のエンティティでは表現しきれないため近似）
     */
    private void updateRotationFromQuat(com.github.stephengold.joltjni.Quat q) {
        // ローカル +Y 軸がどこを向いているかから yaw/pitch を求める
        float x = q.getX();
        float y = q.getY();
        float z = q.getZ();
        float w = q.getW();

        // 回転行列の 2 列目（ローカル +Y の行き先）= (2(xy - wz), 1-2(x²+z²), 2(yz + wx))
        double upX = 2.0 * (x * y - w * z);
        double upY = 1.0 - 2.0 * (x * x + z * z);
        double upZ = 2.0 * (y * z + w * x);

        double yaw = Math.toDegrees(Math.atan2(upX, upZ));
        double pitch = Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, upY))));

        setYRot((float) yaw);
        setXRot((float) pitch);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_KIND, KIND_ASSEMBLER);
        this.entityData.define(DATA_FACING, Direction.NORTH.ordinal());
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
    public Packet<?> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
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
