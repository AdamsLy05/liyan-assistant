/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.LocalProfile
import com.myai.afterimage.domain.Stats
import com.myai.afterimage.ui.components.AppTopBar
import com.myai.afterimage.ui.components.StaggeredAppear
import com.myai.afterimage.ui.components.ProfileAvatar
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.theme.LiyanType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * 本机账户页。
 *
 * 理砚采用本地优先模型，不伪造一个没有服务端的登录按钮。这一页现在承担
 * "我的"：本机身份、数据概况、成就，以及工作区和发布说明的明确入口。
 * 同步若要接入，应作为独立的数据产品能力，而不是摆一个禁用按钮。
 */
@Composable
fun AccountScreen(
    onBack: () -> Unit,
    onOpenWorkspace: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onEditProfile: () -> Unit = {},
    profileOverride: LocalProfile? = null
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    var convCount by remember { mutableStateOf(-1) }
    var recordDays by remember { mutableStateOf(-1) }
    var streak by remember { mutableStateOf(-1) }
    var badges by remember { mutableStateOf<List<com.myai.afterimage.domain.Badge>>(emptyList()) }
    val liveProfile by AppGraph.profile.profile.collectAsStateWithLifecycle()
    val profile = profileOverride ?: liveProfile

    LaunchedEffect(Unit) {
        val snap = withContext(Dispatchers.IO) {
            runCatching {
                val today = LocalDate.now()
                val rows = AppGraph.records.between(LocalDate.of(2000, 1, 1), today)
                val s = Stats.summarize(rows, today)
                val convs = AppGraph.conversations.observeConversations().first()
                Triple(convs.size, s.days, s.currentStreak)
            }.getOrDefault(Triple(0, 0, 0))
        }
        convCount = snap.first
        recordDays = snap.second
        streak = snap.third
        badges = withContext(Dispatchers.IO) {
            runCatching {
                val today = LocalDate.now()
                val rows = AppGraph.records.between(LocalDate.of(2000, 1, 1), today)
                com.myai.afterimage.domain.Badges.compute(rows, today)
            }.getOrDefault(emptyList())
        }
    }

    Box(Modifier.fillMaxSize().liyanThemeBackground(colors)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶栏走 AppTopBar：原来这里手写 Row + AppBackButton + 12dp + 标题，
            // 组件内部复刻的正是这套数字（16dp × 10dp、间距 12dp、17sp Medium）
            AppTopBar(title = stringResource(R.string.drawer_account), onBack = onBack)

            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(28.dp))

                StaggeredAppear(index = 0) {
                    ProfileAvatar(profile = profile, size = 88.dp)
                }

                Spacer(Modifier.height(16.dp))
                StaggeredAppear(index = 1) {
                    Text(
                        profile.nickname,
                        color = colors.textPrimary, fontSize = LiyanType.display.fontSize, fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.height(8.dp))
                StaggeredAppear(index = 2) {
                    Text(
                        profile.accountId,
                        color = colors.textTertiary,
                        fontSize = LiyanType.label.fontSize,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(10.dp))
                StaggeredAppear(index = 2) {
                    PillButton(
                        text = stringResource(R.string.profile_edit),
                        onClick = onEditProfile
                    )
                }

                Spacer(Modifier.height(26.dp))
                StaggeredAppear(index = 3) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(colors.surface)
                            .border(0.6.dp, colors.outlineSubtle.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                            .padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        MiniStat(convCount, stringResource(R.string.account_stat_chats))
                        MiniStat(recordDays, stringResource(R.string.account_stat_days))
                        MiniStat(streak, stringResource(R.string.account_stat_streak))
                    }
                }

                Spacer(Modifier.height(26.dp))
                StaggeredAppear(index = 4) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.account_section_badges), color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${badges.count { it.earned }} / ${badges.size}",
                                color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        badges.chunked(3).forEach { rowBadges ->
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowBadges.forEach { b ->
                                    BadgeCell(b, Modifier.weight(1f))
                                }
                                repeat(3 - rowBadges.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                StaggeredAppear(index = 5) {
                    Column(Modifier.fillMaxWidth()) {
                        PillButton(
                            text = stringResource(R.string.account_open_workspace),
                            primary = true,
                            onClick = onOpenWorkspace
                        )
                        Spacer(Modifier.height(10.dp))
                        PillButton(
                            text = stringResource(R.string.account_open_about),
                            onClick = onOpenAbout
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            stringResource(R.string.account_privacy_note),
                            color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 17.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

/** 一枚徽章：拿到的是实心暖色，没拿到的是灰底 + 进度看得见 */
@Composable
private fun BadgeCell(badge: com.myai.afterimage.domain.Badge, modifier: Modifier = Modifier) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(54.dp).clip(CircleShape)
                .background(
                    if (badge.earned) colors.brand
                    else colors.surfaceRaised.copy(alpha = 0.75f)
                )
                .border(
                    1.dp,
                    if (badge.earned) colors.brandDim else colors.outlineSubtle,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (badge.earned) "★" else "·",
                color = if (badge.earned) colors.bg else colors.textTertiary,
                // 22sp = LiyanType.headline、18sp 就近收到 title(17) —— 圆钮里的"★/·"符号
                fontSize = if (badge.earned) LiyanType.headline.fontSize else LiyanType.title.fontSize
            )
        }
        Spacer(Modifier.height(6.dp))
        // 07 §8.1：字号放大后 1 行会把徽章名裁掉 —— 给到 2 行 + 省略号，保证信息可得
        Text(
            badge.title,
            color = if (badge.earned) colors.textPrimary else colors.textTertiary,
            fontSize = LiyanType.caption.fontSize,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            badge.note,
            color = colors.textTertiary.copy(alpha = 0.8f),
            fontSize = LiyanType.caption.fontSize,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniStat(value: Int, label: String) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (value < 0) "…" else value.toString(),
            color = colors.textPrimary, fontSize = LiyanType.number.fontSize, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(3.dp))
        Text(label, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
    }
}

@Composable
private fun PillButton(
    text: String,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val fg = when {
        !enabled -> colors.textTertiary
        primary -> colors.bg
        else -> colors.textSecondary
    }
    Box(
        Modifier.fillMaxWidth().clip(CircleShape)
            .background(
                when {
                    // 禁用态：平底灰，不再用渐变，和"可点"在视觉上分开
                    !enabled -> Brush.horizontalGradient(listOf(colors.surfaceRaised, colors.surfaceRaised))
                    primary -> Brush.horizontalGradient(listOf(colors.brand, colors.brandDim))
                    else -> Brush.horizontalGradient(listOf(colors.surfaceRaised, colors.surface))
                }
            )
            .bounceClick(enabled = enabled, scaleDown = 0.97f, onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontSize = LiyanType.label.fontSize)
    }
}
