/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import com.myai.afterimage.data.experience.DefaultExperience
import com.myai.afterimage.data.experience.ExperienceProfile

val LocalExperience = staticCompositionLocalOf<ExperienceProfile> { DefaultExperience }
