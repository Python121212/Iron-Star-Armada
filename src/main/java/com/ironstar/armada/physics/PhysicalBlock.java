package com.ironstar.armada.physics;

import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.BoxShape;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * 1 個の物理化されたブロック。
 *
 * <p>Minecraft の 1 ブロック = 1 辺 1.0 なので、Jolt 側では
 * 半径 0.5 の立方体（{@link BoxShape}）として扱う。</p>
 */
public final class PhysicalBlock {

    /** ブロック 1 辺の半分（Jolt の half extents）。 */
    private static final float HALF_EXTENT = 0.5f;

    private final Body body;
    private final BlockPos originPos;
    private final net.minecraft.world.phys.Vec3 spawnPos;

    private PhysicalBlock(Body body, BlockPos originPos, net.minecraft.world.phys.Vec3 spawnPos) {
        this.body = body;
        this.originPos = originPos;
        this.spawnPos = spawnPos;
    }

    /**
     * 新しい物理ブロックを生成して物理ワールドに追加する。
     *
     * @param world 物理ワールド
     * @param pos   ブロックのワールド座標（ブロックの中心は pos + 0.5）
     * @param up    アセンブラーが向いている方向（ローカル +Y をこの方向に合わせる）
     */
    public static PhysicalBlock spawn(ArmadaPhysicsWorld world, BlockPos pos, Direction up) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;

        BoxShape shape = new BoxShape(HALF_EXTENT);

        BodyCreationSettings bcs = new BodyCreationSettings();
        bcs.setShape(shape);
        bcs.setPosition(new RVec3(cx, cy, cz));
        bcs.setRotation(rotationFromUp(up));
        bcs.setMotionType(EMotionType.Dynamic);
        bcs.setObjectLayer(ArmadaPhysicsWorld.LAYER_MOVING);
        bcs.setFriction(0.7f);
        bcs.setRestitution(0.15f);
        bcs.setLinearDamping(0.05f);
        bcs.setAngularDamping(0.05f);
        bcs.setAllowSleeping(true);

        BodyInterface bodyInterface = world.system().getBodyInterface();
        Body body = bodyInterface.createBody(bcs);
        bodyInterface.addBody(body, EActivation.Activate);

        return new PhysicalBlock(body, pos, new net.minecraft.world.phys.Vec3(cx, cy, cz));
    }

    /**
     * 「上面」を指定方向へ向ける回転。ローカル (0,1,0) を {@code up} へ回す。
     */
    private static Quat rotationFromUp(Direction up) {
        Vec3 localUp = new Vec3(0f, 1f, 0f);
        return Quat.sFromTo(localUp, vecOf(up));
    }

    private static Vec3 vecOf(Direction dir) {
        return switch (dir) {
            case UP -> new Vec3(0f, 1f, 0f);
            case DOWN -> new Vec3(0f, -1f, 0f);
            case NORTH -> new Vec3(0f, 0f, -1f);
            case SOUTH -> new Vec3(0f, 0f, 1f);
            case WEST -> new Vec3(-1f, 0f, 0f);
            case EAST -> new Vec3(1f, 0f, 0f);
        };
    }

    /** 現在の物理的な位置（ブロック中心）。 */
    public net.minecraft.world.phys.Vec3 position() {
        RVec3 p = body.getPosition();
        return new net.minecraft.world.phys.Vec3(p.x(), p.y(), p.z());
    }

    /** 現在の回転。 */
    public Quat rotation() {
        return body.getRotation();
    }

    /**
     * 叩かれたときに力を加える（impulse）。
     *
     * @param direction 力の方向（正規化されている想定）
     * @param strength  力の大きさ
     */
    public void applyHit(net.minecraft.world.phys.Vec3 direction, float strength) {
        Vec3 impulse = new Vec3(
                (float) (direction.x * strength),
                (float) (direction.y * strength),
                (float) (direction.z * strength));
        body.addImpulse(impulse);
        // 少し回転も与えて「転がる」ようにする
        body.addAngularImpulse(new Vec3(
                (float) (direction.z * strength * 0.35),
                (float) (direction.x * strength * 0.1),
                (float) (-direction.x * strength * 0.35)));
    }

    /** 物理ボディ。 */
    public Body body() {
        return body;
    }

    /** 生成時のブロック座標。 */
    public BlockPos originPos() {
        return originPos;
    }

    /** 物理化した位置（ブロック中心）。 */
    public net.minecraft.world.phys.Vec3 spawnPosition() {
        return spawnPos;
    }
}
