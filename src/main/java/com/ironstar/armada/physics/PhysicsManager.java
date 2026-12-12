package com.ironstar.armada.physics;

import com.ironstar.armada.entity.PhysicsBlockEntity;
import com.ironstar.armada.registry.ModRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * サーバー側の物理ブロックを管理する。
 *
 * <p>ワールド（ディメンション）ごとに物理ブロックを保持し、毎 tick:</p>
 * <ol>
 *   <li>物理ワールドを 1 step 進める</li>
 *   <li>各物理ブロックの位置を {@link PhysicsBlockEntity} へ反映する</li>
 * </ol>
 */
public final class PhysicsManager {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final PhysicsManager INSTANCE = new PhysicsManager();

    /** ワールドごとの物理ブロック。キーは dimension の文字列。 */
    private final Map<String, List<Tracked>> blocksByDimension = new ConcurrentHashMap<>();

    /**
     * 物理エンジンを無効化するフラグ。
     * JVM 引数 {@code -Dironstararmada.disablePhysics=true} で起動すると
     * 物理機能を使わずにゲームを起動できる（トラブルシュート用）。
     */
    private static final boolean DISABLED =
            Boolean.getBoolean("ironstararmada.disablePhysics");

    private ArmadaPhysicsWorld physicsWorld;
    private boolean initialized = false;

    /**
     * 生成済みの地形コライダー。
     * その地点の物理ブロックが全部消えたら破棄する。
     */
    private final Map<String, List<TerrainEntry>> terrainsByDimension = new ConcurrentHashMap<>();

    private PhysicsManager() {
    }

    public static PhysicsManager get() {
        return INSTANCE;
    }

    /**
     * 物理エンジンを初期化する。サーバー起動時に 1 回だけ呼ぶ。
     * 失敗しても例外を投げず、物理機能だけ無効化する。
     */
    public synchronized void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        if (DISABLED) {
            this.physicsWorld = null;
            LOGGER.warn("[Iron Star Armada] Physics disabled via system property "
                    + "(ironstararmada.disablePhysics=true)");
            return;
        }
        try {
            this.physicsWorld = ArmadaPhysicsWorld.get();
            LOGGER.info("[Iron Star Armada] Physics manager initialized");
        } catch (Throwable t) {
            this.physicsWorld = null;
            LOGGER.error("[Iron Star Armada] Failed to initialize the physics engine. "
                    + "Physics blocks will be disabled. "
                    + "Use -Dironstararmada.disablePhysics=true to skip physics entirely.", t);
        }
    }

    public boolean isAvailable() {
        return physicsWorld != null;
    }

    /**
     * ブロックを物理化し、対応するエンティティをワールドにスポーンさせる。
     *
     * @return 生成した物理ブロック。利用不可なら null
     */
    public PhysicalBlock addBlock(ServerLevel level, BlockPos pos, Direction up) {
        return addBlock(level, pos, up, up);
    }

    /**
     * ブロックを物理化し、対応するエンティティをワールドにスポーンさせる。
     *
     * @param up           物理的な上方向（通常は UP）
     * @param visualFacing 見た目の向き（水平 4 方向）
     */
    public PhysicalBlock addBlock(ServerLevel level, BlockPos pos,
                                  Direction up, Direction visualFacing) {
        if (!isAvailable()) {
            return null;
        }

        // 周囲の実際の地形を静的ボディとして取り込み、
        // ブロックが地形に乗る／ぶつかって止まるようにする
        int terrainId = TerrainCollider.build(physicsWorld, level, pos);
        if (terrainId >= 0) {
            terrainsByDimension
                    .computeIfAbsent(key(level), k -> new ArrayList<>())
                    .add(new TerrainEntry(terrainId, pos.immutable()));
        }

        PhysicalBlock physicalBlock = PhysicalBlock.spawn(physicsWorld, pos, up, visualFacing);

        PhysicsBlockEntity entity = PhysicsBlockEntity.create(
                ModRegistry.PHYSICS_BLOCK_ENTITY.get(), level, physicalBlock, visualFacing);

        // create() は setPos しないので、スポーン前に初期位置を入れる
        Vec3 spawn = physicalBlock.position();
        entity.moveTo(spawn.x, spawn.y, spawn.z, 0.0f, 0.0f);
        level.addFreshEntity(entity);

        blocksByDimension
                .computeIfAbsent(key(level), k -> new ArrayList<>())
                .add(new Tracked(physicalBlock, entity));

        LOGGER.info("[Iron Star Armada] Physics block spawned at {}, up={}, facing={}",
                pos, up, visualFacing);
        return physicalBlock;
    }

    /** その座標に物理化されたブロックがあるか。 */
    public PhysicalBlock findByOrigin(ServerLevel level, BlockPos pos) {
        List<Tracked> list = blocksByDimension.get(key(level));
        if (list == null) {
            return null;
        }
        for (Tracked tracked : list) {
            if (tracked.block.originPos().equals(pos)) {
                return tracked.block;
            }
        }
        return null;
    }

    /** ワールド内の物理ブロック一覧（読み取り専用コピー）。 */
    public List<PhysicalBlock> blocks(ServerLevel level) {
        List<Tracked> list = blocksByDimension.get(key(level));
        if (list == null) {
            return List.of();
        }
        List<PhysicalBlock> out = new ArrayList<>(list.size());
        for (Tracked tracked : list) {
            out.add(tracked.block);
        }
        return List.copyOf(out);
    }

    /** 物理ブロックを叩く。 */
    public boolean hit(PhysicalBlock block, Vec3 direction, float strength) {
        if (!isAvailable() || block == null) {
            return false;
        }
        block.applyHit(direction, strength);
        return true;
    }

    /**
     * サーバー tick ごとに呼ぶ。
     *
     * <ol>
     *   <li>物理ワールドを 1 step 進める</li>
     *   <li>各物理ブロックの位置・回転をエンティティへ push する</li>
     *   <li>消えたエンティティのボディを後片付けする</li>
     * </ol>
     */
    public void tick(ServerLevel level) {
        if (!isAvailable()) {
            return;
        }
        try {
            physicsWorld.step();

            List<Tracked> list = blocksByDimension.get(key(level));
            if (list == null || list.isEmpty()) {
                return;
            }

            // 1) 状態をエンティティへ反映（リストは変更しない）
            for (Tracked tracked : list) {
                if (tracked.entity.isRemoved()) {
                    continue;
                }
                Vec3 p = tracked.block.position();
                tracked.entity.applyServerState(p.x, p.y, p.z,
                        tracked.block.rotationQuaternion());
            }

            // 2) 消えたエンティティの後片付け（別パス）
            List<Tracked> dead = new ArrayList<>();
            for (Tracked tracked : list) {
                if (tracked.entity.isRemoved()) {
                    dead.add(tracked);
                }
            }
            if (!dead.isEmpty()) {
                list.removeAll(dead);
                for (Tracked tracked : dead) {
                    physicsWorld.system().getBodyInterface().destroyBody(tracked.block.bodyId());
                }
                // その地点の物理ブロックが全部消えたら地形コライダーも破棄する
                releaseUnusedTerrains(level, list);
            }
        } catch (Throwable t) {
            LOGGER.error("[Iron Star Armada] Physics tick failed", t);
        }
    }

    /**
     * 使われなくなった地形コライダーを破棄する。
     *
     * <p>コライダーは生成元ブロックの近く (半径 16) の物理ブロックのために作られる。
     * その範囲に物理ブロックが 1 つも無くなったら、もう不要なので解放する。</p>
     */
    private void releaseUnusedTerrains(ServerLevel level, List<Tracked> alive) {
        List<TerrainEntry> terrains = terrainsByDimension.get(key(level));
        if (terrains == null || terrains.isEmpty()) {
            return;
        }
        List<TerrainEntry> unused = new ArrayList<>();
        for (TerrainEntry terrain : terrains) {
            boolean needed = false;
            for (Tracked tracked : alive) {
                BlockPos p = tracked.block.originPos();
                if (p.distSqr(terrain.origin()) <= 16.0 * 16.0) {
                    needed = true;
                    break;
                }
            }
            if (!needed) {
                unused.add(terrain);
            }
        }
        if (!unused.isEmpty()) {
            terrains.removeAll(unused);
            for (TerrainEntry terrain : unused) {
                physicsWorld.system().getBodyInterface().destroyBody(terrain.bodyId());
            }
            LOGGER.info("[Iron Star Armada] Released {} unused terrain collider(s)", unused.size());
        }
    }

    /** 物理ブロックを削除する（ボディ破棄＋エンティティ削除）。 */
    public void removeBlock(ServerLevel level, PhysicalBlock block) {
        if (block == null) return;
        List<Tracked> list = blocksByDimension.get(key(level));
        if (list == null) return;
        list.removeIf(tracked -> {
            if (tracked.block == block) {
                if (isAvailable()) {
                    physicsWorld.system().getBodyInterface().destroyBody(block.bodyId());
                }
                tracked.entity.discard();
                return true;
            }
            return false;
        });
    }

    /** プレイヤーが切断したときなど、ワールドの物理ブロックを全て消す。 */
    public void clear(ServerLevel level) {
        List<Tracked> removed = blocksByDimension.remove(key(level));
        if (removed == null || !isAvailable()) {
            return;
        }
        for (Tracked tracked : removed) {
            physicsWorld.system().getBodyInterface().destroyBody(tracked.block.bodyId());
            tracked.entity.discard();
        }
    }

    public ArmadaPhysicsWorld world() {
        return physicsWorld;
    }

    private static String key(ServerLevel level) {
        return level.dimension().location().toString();
    }

    /** 物理ブロックと、それに対応するエンティティ。 */
    private record Tracked(PhysicalBlock block, PhysicsBlockEntity entity) {
    }

    /** 地形コライダーと、その生成元のブロック位置。 */
    private record TerrainEntry(int bodyId, BlockPos origin) {
    }
}
