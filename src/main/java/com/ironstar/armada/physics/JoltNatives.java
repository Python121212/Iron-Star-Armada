package com.ironstar.armada.physics;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * Jolt JNI のネイティブライブラリ（{@code joltjni.dll / .so / .dylib}）を
 * jar から取り出してロードするクラス。
 *
 * <p>jar 内の {@code natives/} に、OS と CPU アーキテクチャごとのネイティブが
 * 同梱されている（{@code joltjni-linux-x64.so} など）。起動時に
 * 実行環境を判定して 1 つだけ展開し、{@link System#load(String)} する。</p>
 *
 * <p>展開先は {@code <gameDir>/ironstararmada/natives/}。一度展開したら
 * サイズが同じ限り再利用する。</p>
 */
public final class JoltNatives {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static boolean loaded = false;

    private JoltNatives() {
        // インスタンス化禁止
    }

    /**
     * ネイティブを展開してロードする。何度呼んでも 1 回しか実行しない。
     *
     * @throws IllegalStateException ネイティブが見つからない、またはロードに失敗した場合
     */
    public static synchronized void load() {
        if (loaded) {
            return;
        }

        String libName = detectLibraryName();
        String resourcePath = "/natives/" + libName;

        try (InputStream in = JoltNatives.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IllegalStateException(
                        "Jolt JNI native library is missing from the mod jar: " + resourcePath);
            }

            Path outDir = FMLPaths.GAMEDIR.get().resolve("ironstararmada").resolve("natives");
            Files.createDirectories(outDir);
            Path outFile = outDir.resolve(libName);

            // 既に同じサイズで展開済みなら再展開しない
            byte[] bytes = in.readAllBytes();
            boolean needWrite = !Files.exists(outFile) || Files.size(outFile) != bytes.length;
            if (needWrite) {
                Path tmp = outDir.resolve(libName + ".tmp");
                Files.write(tmp, bytes);
                Files.move(tmp, outFile, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            }

            System.load(outFile.toAbsolutePath().toString());
            loaded = true;
            LOGGER.info("[Iron Star Armada] Loaded Jolt Physics native: {}", outFile);
        } catch (IOException | UnsatisfiedLinkError e) {
            throw new IllegalStateException("Failed to load the Jolt Physics native library", e);
        }
    }

    /**
     * 実行中の OS / CPU アーキテクチャに合う jar 内ネイティブのファイル名を返す。
     */
    private static String detectLibraryName() {
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        boolean arm = arch.equals("aarch64") || arch.equals("arm64");

        if (osName.contains("win")) {
            // 現状 Windows は x64 のみ同梱
            return "joltjni-windows-x64.dll";
        }
        if (osName.contains("mac") || osName.contains("darwin")) {
            return arm ? "joltjni-macos-arm64.dylib" : "joltjni-macos-x64.dylib";
        }
        if (osName.contains("linux")) {
            return arm ? "joltjni-linux-arm64.so" : "joltjni-linux-x64.so";
        }
        throw new IllegalStateException(
                "Unsupported platform for Jolt Physics: " + osName + " / " + arch);
    }
}
