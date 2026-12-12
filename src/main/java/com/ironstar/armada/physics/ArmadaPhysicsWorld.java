package com.ironstar.armada.physics;

import com.github.stephengold.joltjni.BroadPhaseLayerInterfaceTable;
import com.github.stephengold.joltjni.JobSystem;
import com.github.stephengold.joltjni.JobSystemThreadPool;
import com.github.stephengold.joltjni.Jolt;
import com.github.stephengold.joltjni.JoltPhysicsObject;
import com.github.stephengold.joltjni.ObjectLayerPairFilterTable;
import com.github.stephengold.joltjni.ObjectVsBroadPhaseLayerFilter;
import com.github.stephengold.joltjni.ObjectVsBroadPhaseLayerFilterTable;
import com.github.stephengold.joltjni.PhysicsSystem;
import com.github.stephengold.joltjni.TempAllocator;
import com.github.stephengold.joltjni.TempAllocatorMalloc;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/**
 * Jolt Physics のワールド（{@link PhysicsSystem}）を 1 つ管理するクラス。
 *
 * <p>Minecraft のサーバー側で 1 つの物理ワールドを動かす想定。
 * {@link #step(float)} を毎 tick 呼んでシミュレーションを進める。</p>
 *
 * <p>コリジョンレイヤーは 2 種類:</p>
 * <ul>
 *   <li>{@link #LAYER_MOVING} — 物理化されたブロック（動く物体）</li>
 *   <li>{@link #LAYER_STATIC} — 地面など静的な物体</li>
 * </ul>
 * <p>動く物体同士・動く物体と静的物体は衝突するが、静的物体同士は衝突しない。</p>
 */
public final class ArmadaPhysicsWorld {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** 動く物体のコリジョンレイヤー。 */
    public static final int LAYER_MOVING = 0;
    /** 静的な物体のコリジョンレイヤー。 */
    public static final int LAYER_STATIC = 1;

    private static final int NUM_OBJECT_LAYERS = 2;
    private static final int NUM_BROADPHASE_LAYERS = 1;

    /** MC の 1 tick = 50ms。Jolt には秒で渡す。 */
    public static final float TIMESTEP = 0.05f;

    private static ArmadaPhysicsWorld instance;

    private final PhysicsSystem physicsSystem;
    private final TempAllocator tempAllocator;
    private final JobSystem jobSystem;

    private ArmadaPhysicsWorld() {
        // 1. ネイティブをロード
        JoltNatives.load();

        // 2. アロケータ・コールバックを初期化（多重初期化を避けるためフラグ管理は Jolt 側）
        JoltPhysicsObject.startCleaner();
        Jolt.registerDefaultAllocator();
        Jolt.installDefaultAssertCallback();
        Jolt.installDefaultTraceCallback();

        // 3. ファクトリと標準型の登録
        if (!Jolt.newFactory()) {
            LOGGER.warn("[Iron Star Armada] Jolt factory was already created");
        }
        Jolt.registerTypes();

        // 4. コリジョンレイヤーの設定
        ObjectLayerPairFilterTable ovoFilter = new ObjectLayerPairFilterTable(NUM_OBJECT_LAYERS);
        ovoFilter.enableCollision(LAYER_MOVING, LAYER_MOVING);
        ovoFilter.enableCollision(LAYER_MOVING, LAYER_STATIC);
        ovoFilter.disableCollision(LAYER_STATIC, LAYER_STATIC);

        BroadPhaseLayerInterfaceTable layerMap =
                new BroadPhaseLayerInterfaceTable(NUM_OBJECT_LAYERS, NUM_BROADPHASE_LAYERS);
        layerMap.mapObjectToBroadPhaseLayer(LAYER_MOVING, 0);
        layerMap.mapObjectToBroadPhaseLayer(LAYER_STATIC, 0);

        ObjectVsBroadPhaseLayerFilter ovbFilter = new ObjectVsBroadPhaseLayerFilterTable(
                layerMap, NUM_BROADPHASE_LAYERS, ovoFilter, NUM_OBJECT_LAYERS);

        // 5. PhysicsSystem の作成
        this.physicsSystem = new PhysicsSystem();
        this.physicsSystem.init(
                4096,   // maxBodies
                0,      // numBodyMutexes (0 = デフォルト)
                65536,  // maxBodyPairs
                20480,  // maxContacts
                layerMap, ovbFilter, ovoFilter);
        this.physicsSystem.optimizeBroadPhase();

        // 6. 一時アロケータとジョブシステム
        this.tempAllocator = new TempAllocatorMalloc();
        int workers = Math.max(1, Runtime.getRuntime().availableProcessors() / 2);
        this.jobSystem = new JobSystemThreadPool(
                Jolt.cMaxPhysicsJobs, Jolt.cMaxPhysicsBarriers, workers);

        LOGGER.info("[Iron Star Armada] Jolt Physics world initialized (workers={})", workers);
    }

    /** 共有の物理ワールドを返す（初回呼び出し時に初期化）。 */
    public static synchronized ArmadaPhysicsWorld get() {
        if (instance == null) {
            instance = new ArmadaPhysicsWorld();
        }
        return instance;
    }

    /** 物理ワールドが既に初期化されているか。 */
    public static synchronized boolean isInitialized() {
        return instance != null;
    }

    /** シミュレーションを 1 tick 進める。 */
    public void step() {
        step(TIMESTEP);
    }

    /** 指定した秒数だけシミュレーションを進める。 */
    public void step(float deltaSeconds) {
        if (deltaSeconds <= 0f) {
            return;
        }
        int collisionSteps = 1;
        physicsSystem.update(deltaSeconds, collisionSteps, tempAllocator, jobSystem);
    }

    /** 内部の {@link PhysicsSystem}。ボディの生成・移動に使う。 */
    public PhysicsSystem system() {
        return physicsSystem;
    }

}
