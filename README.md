# Iron Star Armada

Minecraft **1.20.1** / **Minecraft Forge** 用の Mod プロジェクトです。
現在は「Forge に正しく読み込まれる最小構成（何もしない Mod）」の段階です。

## 構成

| 項目 | 内容 |
|------|------|
| Minecraft | 1.20.1 |
| Forge | 47.4.0 |
| Java | 17 |
| Mod ID | `ironstararmada` |
| パッケージ | `com.ironstar.armada` |

## ビルド方法

### GitHub Actions でビルド（推奨）

`main` ブランチに push すると自動でビルドされ、

- **Actions の Artifacts** に jar が保存されます
- **Releases** に `v<ビルド番号>` というタグで jar が添付されます

手動実行する場合は Actions タブ → `Build` → `Run workflow` から実行できます。

### ローカルでビルド

Java 17 が必要です。

```bash
./gradlew build
```

完成した jar は `build/libs/` に出力されます。

## 開発環境で起動

```bash
./gradlew runClient   # クライアント起動
./gradlew runServer   # サーバー起動
```

## ファイル構成

```
src/main/java/com/ironstar/armada/IronStarArmada.java  # メイン Mod クラス
src/main/resources/META-INF/mods.toml                  # Mod メタデータ
src/main/resources/pack.mcmeta                         # リソースパック情報
build.gradle                                           # ForgeGradle 設定
gradle.properties                                      # バージョン・Mod 情報
.github/workflows/build.yml                            # GitHub Actions ビルド
```
