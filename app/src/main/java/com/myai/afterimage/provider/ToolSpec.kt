/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

/**
 * 工具副作用分级。
 *
 * - [READ]：只查不改，直接执行；
 * - [WRITE]：会改本地数据，执行前必须得到用户确认（可撤销的写也一样）；
 * - [DANGER]：删除 / 清空 / 对外发送。只允许注册具有回收、确认与审计闭环的能力；
 *   例如 file_delete 先移入理砚回收目录，而不是直接抹除。
 */
enum class RiskLevel { READ, WRITE, DANGER }

/**
 * 一个可被模型调用的工具。
 *
 * [parametersJson] 是 JSON Schema 字符串（OpenAI tools 协议原样使用）。
 * 校验不在这里做 —— 执行器必须自己再验一遍参数，模型给的参数不能信。
 */
data class ToolSpec(
    val name: String,
    val description: String,
    val parametersJson: String,
    val risk: RiskLevel
)
