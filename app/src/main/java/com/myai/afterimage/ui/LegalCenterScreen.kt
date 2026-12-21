/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myai.afterimage.ui.components.AppGroupDivider
import com.myai.afterimage.ui.components.AppGroupRow
import com.myai.afterimage.ui.components.AppGroupSurface
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import kotlinx.coroutines.launch

private data class LegalDocument(
    val title: String,
    val updated: String,
    val sections: List<Pair<String, String>>
)

private val privacyPolicy = LegalDocument(
    title = "隐私政策",
    updated = "生效日期：2026-12-11",
    sections = listOf(
        "适用范围" to "理砚助手是一款本地优先的个人工作与对话应用。本政策说明应用如何处理用户主动输入、设备文件、模型请求与本机配置。",
        "处理的数据" to "应用会保存用户创建的记录、手记、会话、消息、附件快照、工作区文件索引、扩展配置与活动审计。附件快照可能包含文件名、MIME、大小、文本内容，以及图片/PDF/音视频的内联数据。用户主动发送模型请求时，这些内容可能离开设备并进入所选服务。",
        "模型与第三方服务" to "API 请求只发送给用户当前配置的模型地址。具体第三方服务商的数据保留、训练和跨境处理规则由该服务商决定；应用不能代替其作出承诺。",
        "凭证与密钥" to "API Key、OAuth Token 和 SSH 密码使用 Android Keystore 或仅驻留内存的方式处理，不写入普通备份、日志或本政策页面。",
        "文件与缓存" to "附件通过 Android 系统选择器读取。文本附件可被解码并随请求发送；图片与 Gemini 支持的媒体会以 Base64 内联数据发送。临时数据在请求或会话生命周期结束后不再新增独立副本。",
        "删除与控制" to "用户可删除消息、会话、记录、附件引用、扩展与工作区文件。删除应用数据会清除本机数据库和偏好，但不会删除用户自行导出到其他位置的备份。",
        "日志与诊断" to "工具审计和应用内活动日志保存在本地，仅记录必要摘要。应用当前不集成第三方广告、追踪或崩溃分析 SDK。",
        "联系与更新" to "运营主体、联系邮箱和正式投诉渠道：[待主体信息确认]。政策发生重大变化时将通过应用内更新日志说明。"
    )
)

private val termsOfUse = LegalDocument(
    title = "使用条款",
    updated = "生效日期：2026-12-11",
    sections = listOf(
        "服务说明" to "理砚助手提供本地记录、AI 对话、工具调用、文件处理和设备连接能力。实际可用功能取决于设备、系统权限、用户配置和第三方模型服务。",
        "用户责任" to "用户应妥善保管设备、API Key、访问令牌和备份，并确保输入的第三方内容拥有合法使用权。",
        "生成内容" to "AI 生成内容可能不准确、不完整或包含不适用建议。用户应在执行命令、修改文件、发布内容或作出重要决定前自行核验。",
        "禁止用途" to "不得利用本应用实施违法活动、未授权访问、恶意代码执行、侵犯他人隐私或规避第三方服务的安全限制。",
        "第三方服务" to "模型、插件、连接器、MCP、GitHub、SSH 等外部能力受对应服务条款约束。第三方不可用时，应用不保证其持续可用。",
        "服务变更与责任" to "实验版功能可能调整或回退。因设备故障、用户误操作、第三方服务中断或未备份造成的数据风险，应在合理法律范围内由用户与相应服务方承担。",
        "适用法域与联系" to "适用法域、争议解决方式、运营主体和联系方式：[待正式主体信息确认]。"
    )
)

private val licenses = LegalDocument(
    title = "开源许可证与致谢",
    updated = "构建版本：2.2.0",
    sections = listOf(
        "AndroidX / Jetpack Compose" to "AndroidX、Jetpack Compose、Material 3、Lifecycle 与 Activity Compose，Apache License 2.0。",
        "Kotlin" to "Kotlin 标准库与编译器工具链，Apache License 2.0。",
        "Room" to "AndroidX Room，Apache License 2.0。",
        "OkHttp" to "Square OkHttp 4.x，Apache License 2.0。",
        "SSHj" to "SSHj 0.38.0，Apache License 2.0；其密码学依赖的许可证原文须随发布归档继续核对。",
        "Bouncy Castle" to "BouncyCastle 1.75，Bouncy Castle License（MIT 风格）。用于 SSH/TLS 相关密码学能力。",
        "SLF4J" to "SLF4J 2.x，MIT License。SSHj 的日志门面依赖。",
        "测试组件" to "JUnit 4、Robolectric、Roborazzi 与 AndroidX Test 仅进入测试构建，不进入用户运行时。",
        "体验材质与音效" to "十套环境材质与 3 个提示音由项目内生成脚本使用数学场、噪声和振荡器确定性生成，未复制第三方图片或音频。生成脚本和资源说明随 APK 交付。",
        "素材与商标" to "理砚名称、原创图形与界面设计归项目作者所有。Android Material 图标来自 AndroidX Material Icons（Apache License 2.0）。未声明的第三方字体、图标、音效或模型素材不得默认视为已授权。"
    )
)

private val copyrightNotice = LegalDocument(
    title = "版权与软件授权",
    updated = "版本：2.2.0",
    sections = listOf(
        "版权" to "© 2026 李炎（AdamsLy）。理砚助手的原创代码、文字和界面设计的署名权保留。",
        "软件授权" to "本项目尚未宣布 MIT、Apache-2.0 或其他对外开源许可证。正式授权方式待项目负责人确认，不得将第三方依赖许可证与本软件自身授权混淆。",
        "用户数据" to "用户创建的内容归用户所有。应用不会因本地处理或模型请求而主张用户内容的所有权。",
        "致谢" to "感谢 AndroidX、Kotlin、OkHttp、Room、SSHj、Robolectric、Roborazzi 及其维护者。用户提供资源包中的设计示例仅作为研究与实现参考，未直接打包未经确认的素材。"
    )
)

@Composable
fun LegalCenterScreen(onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    var selected by remember { mutableStateOf<LegalDocument?>(null) }
    val doc = selected
    val docState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().liyanThemeBackground(colors)) {
        AppTopBarSolid(
            title = doc?.title ?: "法律与声明",
            onBack = { if (doc == null) onBack() else selected = null }
        )
        if (doc == null) {
            LazyColumn(
                Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading),
                contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Text(
                        "数据如何流动，承诺到什么边界，都在这里写清楚。",
                        color = colors.textSecondary,
                        style = LiyanType.body
                    )
                }
                item {
                    AppGroupSurface {
                        LegalRow(privacyPolicy, Icons.Rounded.Security) { selected = it }
                        AppGroupDivider()
                        LegalRow(termsOfUse, Icons.Rounded.Gavel) { selected = it }
                        AppGroupDivider()
                        LegalRow(licenses, Icons.Rounded.Description) { selected = it }
                        AppGroupDivider()
                        LegalRow(copyrightNotice, Icons.Rounded.Policy) { selected = it }
                    }
                }
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading),
                state = docState,
                contentPadding = PaddingValues(22.dp, 18.dp, 22.dp, 40.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Text(doc.updated, color = colors.textTertiary, style = LiyanType.caption)
                }
                item {
                    AppGroupSurface {
                        doc.sections.forEachIndexed { index, section ->
                            AppGroupRow(
                                title = "${(index + 1).toString().padStart(2, '0')}  ${section.first}",
                                showChevron = false,
                                onClick = {
                                    scope.launch { docState.animateScrollToItem(index + 2) }
                                }
                            )
                            if (index < doc.sections.lastIndex) AppGroupDivider()
                        }
                    }
                }
                items(doc.sections.size) { index ->
                    val (heading, body) = doc.sections[index]
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.Top) {
                            Text(
                                (index + 1).toString().padStart(2, '0'),
                                color = colors.brand,
                                style = LiyanType.label,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(end = 9.dp)
                            )
                            Text(
                                heading,
                                color = colors.textPrimary,
                                style = LiyanType.title,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        SelectionContainer {
                            Text(
                                body,
                                color = colors.textSecondary,
                                style = LiyanType.bodyLarge,
                                lineHeight = LiyanType.bodyLarge.lineHeight * 1.12f
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalRow(
    doc: LegalDocument,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: (LegalDocument) -> Unit
) {
    AppGroupRow(
        title = doc.title,
        subtitle = doc.updated,
        icon = icon,
        onClick = { onClick(doc) }
    )
}
