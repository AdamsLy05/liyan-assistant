/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Sizes
import com.myai.afterimage.ui.theme.Spacing
import com.myai.afterimage.system.SensoryEvent
import com.myai.afterimage.system.SensoryOrchestrator

/**
 * One calm grouping surface for related rows. It intentionally replaces grids of
 * individually outlined cards: the page gets one boundary and the content carries
 * hierarchy through typography and spacing.
 */
@Composable
fun AppGroupSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalLiyanColors.current
    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = Radius.lg,
        contentPadding = Spacing.xs,
        content = content
    )
}

@Composable
fun AppSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null
) {
    val colors = LocalLiyanColors.current
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.xs, vertical = Spacing.sm)
    ) {
        Text(
            title,
            style = LiyanType.title,
            color = colors.textPrimary,
            fontWeight = FontWeight.SemiBold
        )
        if (!supporting.isNullOrBlank()) {
            Text(
                supporting,
                style = LiyanType.caption,
                color = colors.textTertiary,
                modifier = Modifier.padding(top = Spacing.xxs)
            )
        }
    }
}

@Composable
fun AppGroupRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    trailingText: String? = null,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.listItemMin)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = title) {
                        SensoryOrchestrator.emit(context, SensoryEvent.NAVIGATE)
                        onClick()
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = iconTint ?: colors.textSecondary,
                modifier = Modifier.size(Sizes.iconMd)
            )
            Spacer(Modifier.size(Spacing.md))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = LiyanType.subtitle,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = LiyanType.caption,
                    color = colors.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Spacing.xxs)
                )
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Text(trailingText, style = LiyanType.caption, color = colors.textTertiary)
            Spacer(Modifier.size(Spacing.sm))
        }
        if (showChevron) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(Sizes.iconSm)
            )
        }
    }
}

@Composable
fun AppGroupDivider(modifier: Modifier = Modifier) {
    val colors = LocalLiyanColors.current
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = Spacing.gutter)
    ) {
        Hairline(color = colors.hairline)
    }
}
