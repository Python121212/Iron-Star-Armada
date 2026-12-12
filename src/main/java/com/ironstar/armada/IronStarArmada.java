package com.ironstar.armada;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Iron Star Armada - メインの Mod クラス。
 *
 * <p>現時点では「Forge に正しく読み込まれること」だけを目的とした最小構成です。
 * アイテム・ブロック・エンティティなどのコンテンツは今後のステップで追加していきます。</p>
 */
@Mod(IronStarArmada.MODID)
public class IronStarArmada {

    /** Mod ID。{@code gradle.properties} の {@code mod_id} と一致させること。 */
    public static final String MODID = "ironstararmada";

    /** slf4j ロガー（ゲームのログに出力する）。 */
    public static final Logger LOGGER = LogUtils.getLogger();

    public IronStarArmada() {
        // Mod のコンストラクタ。Forge が Mod をロードするときに 1 度だけ呼ばれます。
        // ここでは何もせず、読み込まれたことだけをログに残します。
        LOGGER.info("[Iron Star Armada] Mod が読み込まれました (Minecraft 1.20.1 / Forge)");
    }
}
