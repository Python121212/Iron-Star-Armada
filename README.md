# Iron Star Armada

Minecraft **1.20.1** / **Minecraft Forge** 用の Mod プロジェクトです。
最終目標は「Create Aeronautics のようにブロックで船や宇宙戦艦を作り、ロードなしで宇宙へ行ける Mod」。

現在は **v0.2.0: 物理エンジン（Jolt Physics）+ Physics Assembler** まで実装済みです。

## 構成

| 項目 | 内容 |
|------|------|
| Minecraft | 1.20.1 |
| Forge | 47.4.0 |
| Java | 17 |
| Mod ID | `ironstararmada` |
| パッケージ | `com.ironstar.armada` |
| 物理エンジン | Jolt Physics (jolt-jni 5.1.0) |

## 実装済みの機能

### Physics Assembler（物理アセンブラー）

- 鉄インゴット 8 個でクラフト可能
- **任意の面に設置可能**。設置面と視線に応じて向きが変わる
- **右クリックで物理化**: そのブロック 1 個が 1×1×1 の動的剛体になる
- アセンブラー本体（見た目）は物理ボディと一緒に移動・回転
- **左クリックでインパルス**が加わり、転がる
- サーバー権威で毎 tick シミュレーション → クライアントへ位置同期（マルチプレイ対応）

### 物理エンジンについて

Rapier は Java 19 専用バインディングのため、Java 17 固定の 1.20.1 Forge では使えません。
代替として **Jolt Physics (jolt-jni)** を採用しています。

- Java 11 互換の 5.1.0 系を使用
- Windows / Linux / macOS（x64 + arm64）のネイティブを jar に同梱（約 19MB）
- 初回起動時に `<gameDir>/ironstararmada/natives/` へ展開してロード

## ビルド

### GitHub Actions（推奨）

`main` に push すると自動でビルドされ、

- **Actions の Artifacts** に jar が保存されます
- **Releases** に `v<mod_version>` タグで jar が添付されます

手動実行は Actions タブ → `Build` → `Run workflow`。

### ローカル

Java 17 が必要です。

```bash
./gradlew build        # build/libs/ironstararmada-<version>.jar
./gradlew runClient    # 開発用クライアント起動
```

## ファイル構成

```
src/main/java/com/ironstar/armada/
├── IronStarArmada.java              # メインクラス（tick 処理・イベント）
├── block/PhysicsAssemblerBlock.java # アセンブラーブロック
├── entity/PhysicsBlockEntity.java   # 物理ブロックを描画するエンティティ
├── physics/
│   ├── JoltNatives.java             # ネイティブの展開・ロード
│   ├── ArmadaPhysicsWorld.java      # Jolt PhysicsSystem の管理
│   ├── PhysicalBlock.java           # 1 個の物理ブロック
│   └── PhysicsManager.java          # ワールドごとの物理ブロック管理
├── client/
│   ├── ClientSetup.java             # レンダラー登録
│   └── PhysicsBlockRenderer.java    # ブロック描画
└── registry/ModRegistry.java        # ブロック・アイテム・エンティティ登録
```

## 次のマイルストーン

1. **船の建造** — 複数ブロックを 1 つの剛体として結合する
2. **操縦** — 推進力・操舵・浮上
3. **シームレス宇宙** — 高度上限から宇宙空間への遷移
4. **複数惑星とマルチスポーン**
5. **戦闘** — 砲撃・シールド・エネルギー
