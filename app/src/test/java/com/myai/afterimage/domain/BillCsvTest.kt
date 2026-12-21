/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 账单解析测试。
 *
 * 这份代码的价值全在"能不能认对"：认错一行，用户一个月的账就错一笔。
 * 样例照支付宝/微信真实导出格式写（含前置说明行、¥ 前缀、收入行）。
 */
class BillCsvTest {

    private val alipay = """
        支付宝交易记录明细查询
        账号:[test@example.com]
        起始日期:[2026-11-01 00:00:00]    终止日期:[2026-12-01 00:00:00]
        ---------------------------------交易记录明细列表------------------------------------
        交易时间,交易分类,交易对方,对方账号,商品说明,收/支,金额,收/付款方式,交易状态,交易订单号,商家订单号,备注,
        2026-11-02 12:30:00,餐饮美食,老王面馆,,牛肉面,支出,28.00,余额宝,交易成功,20261102001,,
        2026-11-03 09:10:00,交通出行,地铁,,乘车码,支出,4.00,余额宝,交易成功,20261103002,,
        2026-11-04 10:00:00,转账,张三,,收到转账,收入,100.00,余额,交易成功,20261104003,,
    """.trimIndent()

    private val wechat = """
        微信支付账单明细
        微信昵称:[test]
        起始时间:[2026-11-01 00:00:00] 终止时间:[2026-12-01 00:00:00]
        ----------------------微信支付账单明细列表--------------------
        交易时间,交易类型,交易对方,商品,收/支,金额(元),支付方式,当前状态,交易单号,商户单号,备注
        2026-11-05 19:20:00,商户消费,某某超市,日用品,支出,¥45.50,零钱,支付成功,1,2,
        2026-11-05 20:00:00,商户消费,"咖啡, 书店",书,支出,¥32.00,零钱,支付成功,3,4,
    """.trimIndent()

    @Test
    fun `解析支付宝账单并跳过收入`() {
        val rows = BillCsv.parse(alipay)
        assertEquals(2, rows.size)
        assertEquals(LocalDate.of(2026, 11, 2), rows[0].date)
        assertEquals(28.0, rows[0].amount, 0.001)
        assertEquals("老王面馆", rows[0].merchant)
        assertEquals("牛肉面", rows[0].note)
    }

    @Test
    fun `解析微信账单并去掉货币符号`() {
        val rows = BillCsv.parse(wechat)
        assertEquals(2, rows.size)
        assertEquals(45.5, rows[0].amount, 0.001)
        assertEquals(32.0, rows[1].amount, 0.001)
    }

    @Test
    fun `引号里的逗号不会切断列`() {
        val cols = BillCsv.splitCsv("""2026-11-05 20:00:00,商户消费,"咖啡, 书店",书,支出,¥32.00""")
        assertEquals(6, cols.size)
        assertEquals("咖啡, 书店", cols[2])
    }

    @Test
    fun `按天汇总`() {
        val days = BillCsv.summarize(BillCsv.parse(wechat))
        assertEquals(1, days.size)
        assertEquals(77.5, days[0].total, 0.001)
        assertEquals(2, days[0].count)
    }

    @Test
    fun `认不出表头就返回空，不瞎猜`() {
        assertTrue(BillCsv.parse("随便一段文字\n没有表头").isEmpty())
        assertTrue(BillCsv.parse("").isEmpty())
    }
}
