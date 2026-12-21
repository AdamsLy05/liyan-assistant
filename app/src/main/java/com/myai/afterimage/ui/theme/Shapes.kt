/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * 形状令牌（05 §7.4）。
 *
 * 组件按**角色**取形状，不按数字取：输入框 `field`、卡片 `card`、面板 `sheet`、胶囊 `pill`。
 * 这样哪天要"整体更方正一点"，改这里一处，而不是全工程搜 `18.dp`。
 */
object LiyanShapes {

    val xs = RoundedCornerShape(Radius.xs)
    val sm = RoundedCornerShape(Radius.sm)
    val md = RoundedCornerShape(Radius.md)
    val lg = RoundedCornerShape(Radius.lg)
    val xl = RoundedCornerShape(Radius.xl)
    val pill = CircleShape

    /** 角色化别名 */
    val field = RoundedCornerShape(Radius.field)
    val card = RoundedCornerShape(Radius.card)
    val sheet = RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet)
    val dialog = RoundedCornerShape(Radius.dialog)
    val chip = RoundedCornerShape(Radius.chip)

    /** 底部面板只圆上面两角；顶部面板只圆下面两角 */
    val sheetTop = RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet)
    val sheetBottom = RoundedCornerShape(bottomStart = Radius.sheet, bottomEnd = Radius.sheet)

    /** 细分隔线（比 hairline 更轻，用于列表项之间） */
    val hairlineBottom = RoundedCornerShape(0.dp)

    /** Material 组件用的映射 */
    val material = Shapes(
        extraSmall = xs,
        small = sm,
        medium = field,
        large = card,
        extraLarge = RoundedCornerShape(Radius.xl)
    )
}
