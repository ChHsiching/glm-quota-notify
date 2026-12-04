package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.api.ModelUsageEntry
import io.github.chhsiching.glmquotanotify.api.UsageDetail
import io.github.chhsiching.glmquotanotify.ui.UsageTrend
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UsageTrendMissingTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `an incomplete model stack shows unknown while an observed zero stays zero`() {
        val detail = UsageDetail(null, listOf("14:00", "15:00"), listOf(
            model("A", mapOf("totalCreditsUsage" to listOf(0.0, 120.0))),
            model("B", mapOf("totalCreditsUsage" to listOf(0.0, null))),
        ))
        compose.setContent { GqnTheme(darkTheme = false) { UsageTrend(detail) } }

        compose.onNodeWithContentDescription("今天 15:00，暂无 积分").assertExists()
        compose.onNodeWithText("暂无 积分").assertExists()
        compose.onNodeWithText("120").assertExists()
        compose.onAllNodesWithText("暂无").assertCountEquals(3)
        compose.onNodeWithContentDescription("今天 14:00，0 积分").performClick()
        compose.onNodeWithText("0 积分").assertExists()
        compose.onAllNodesWithText("0%").assertCountEquals(2)
    }

    @Test
    fun `an unnamed entry makes the model total unknown without hiding named data`() {
        val detail = UsageDetail(null, listOf("14:00"), listOf(
            model("A", mapOf("totalCreditsUsage" to listOf(40.0))),
            ModelUsageEntry(null, null, null, null, mapOf("totalCreditsUsage" to listOf(10.0))),
        ))
        compose.setContent { GqnTheme(darkTheme = false) { UsageTrend(detail) } }

        compose.onNodeWithContentDescription("今天 14:00，暂无 积分").assertExists()
        compose.onNodeWithText("暂无 积分").assertExists()
        compose.onNodeWithText("40").assertExists()
        compose.onNodeWithText("— 暂无数据").assertExists()
        compose.onNode(hasText("A") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("今天 14:00，暂无 积分").assertExists()
    }

    @Test
    fun `a token alias is used only when the total series is absent`() {
        val detail = UsageDetail(null, listOf("13:00", "14:00"), listOf(
            model("A", mapOf("totalTokensUsage" to listOf(null, 100.0), "tokensUsage" to listOf(999.0, 999.0))),
            model("B", mapOf("tokensUsage" to listOf(30.0, 40.0))),
        ))
        compose.setContent { GqnTheme(darkTheme = false) { UsageTrend(detail, initialTokens = true) } }

        compose.onNodeWithContentDescription("今天 14:00，140 Token").assertExists()
        compose.onAllNodesWithText("140 Token").assertCountEquals(2)
        compose.onNodeWithContentDescription("今天 13:00，暂无 Token").performClick()
        compose.onNodeWithText("暂无 Token").assertExists()
        compose.onNodeWithText("30").assertExists()
    }

    @Test
    fun `type totals recover when an unknown series is hidden and modes stay independent`() {
        val detail = UsageDetail(null, listOf("13:00", "14:00"), listOf(
            model("A", mapOf(
                "totalCreditsUsage" to listOf(100.0, 20.0),
                "totalTokensUsage" to listOf(300.0, 400.0),
                "uncachedInputTokensUsage" to listOf(10.0, 0.0),
                "cachedInputTokensUsage" to listOf(20.0, 0.0),
                "outputTokensUsage" to listOf(30.0, 0.0),
            )),
            model("B", mapOf(
                "totalCreditsUsage" to listOf(50.0, null),
                "totalTokensUsage" to listOf(Double.NaN, 0.0),
                "uncachedInputTokensUsage" to listOf(Double.NaN, 0.0),
                "cachedInputTokensUsage" to listOf(40.0, 0.0),
                "outputTokensUsage" to listOf(50.0, 0.0),
            )),
        ))
        compose.setContent { GqnTheme(darkTheme = false) { UsageTrend(detail, initialTokens = true, initialByType = true) } }

        compose.onNodeWithContentDescription("今天 14:00，0 Token").assertExists()
        compose.onNodeWithContentDescription("今天 13:00，暂无 Token").performClick()
        compose.onNodeWithText("60").assertExists()
        compose.onNodeWithText("80").assertExists()
        compose.onNode(hasText("输入") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("今天 13:00，140 Token").assertExists()
        compose.onNodeWithText("— 暂无数据").assertDoesNotExist()
        compose.onNodeWithText("模型").performClick()
        compose.onNodeWithContentDescription("今天 13:00，暂无 Token").assertExists()
        compose.onNodeWithText("积分").performClick()
        compose.onNodeWithContentDescription("今天 13:00，150 积分").assertExists()
        compose.onNodeWithContentDescription("今天 14:00，暂无 积分").performClick()
        compose.onNodeWithText("暂无 积分").assertExists()
    }

    @Test
    fun `an axis with no model records is unknown in every mode`() {
        val detail = UsageDetail(null, listOf("14:00"), emptyList())
        compose.setContent { GqnTheme(darkTheme = false) { UsageTrend(detail) } }

        compose.onNodeWithContentDescription("今天 14:00，暂无 积分").assertExists()
        compose.onNodeWithText("类型").performClick()
        compose.onNodeWithContentDescription("今天 14:00，暂无 积分").assertExists()
        listOf("输入", "缓存命中", "输出").forEach { name ->
            compose.onNode(hasText(name) and hasClickAction()).performClick()
        }
        compose.onNodeWithContentDescription("今天 14:00，暂无 积分").assertExists()
        compose.onNodeWithText("Token").performClick()
        compose.onNodeWithContentDescription("今天 14:00，暂无 Token").assertExists()
        compose.onNodeWithText("模型").performClick()
        compose.onNodeWithContentDescription("今天 14:00，暂无 Token").assertExists()
    }

    @Test
    fun `hiding all available series displays a zero visible total`() {
        val detail = UsageDetail(null, listOf("14:00"), listOf(
            model("A", mapOf(
                "totalCreditsUsage" to listOf(60.0),
                "uncachedInputCreditsUsage" to listOf(20.0),
                "cachedInputCreditsUsage" to listOf(10.0),
                "outputCreditsUsage" to listOf(30.0),
            )),
            model("B", mapOf(
                "totalCreditsUsage" to listOf(40.0),
                "uncachedInputCreditsUsage" to listOf(10.0),
                "cachedInputCreditsUsage" to listOf(10.0),
                "outputCreditsUsage" to listOf(20.0),
            )),
        ))
        compose.setContent { GqnTheme(darkTheme = false) { UsageTrend(detail) } }

        listOf("A", "B").forEach { name ->
            compose.onNode(hasText(name) and hasClickAction()).performClick()
        }
        compose.onNodeWithContentDescription("今天 14:00，0 积分").assertExists()
        compose.onNodeWithText("0 积分").assertExists()
        compose.onNodeWithText("— 暂无数据").assertDoesNotExist()
        compose.onNode(hasText("A") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("今天 14:00，60 积分").assertExists()

        compose.onNodeWithText("类型").performClick()
        listOf("输入", "缓存命中", "输出").forEach { name ->
            compose.onNode(hasText(name) and hasClickAction()).performClick()
        }
        compose.onNodeWithContentDescription("今天 14:00，0 积分").assertExists()
        compose.onNodeWithText("0 积分").assertExists()
        compose.onNodeWithText("— 暂无数据").assertDoesNotExist()
    }

    @Test
    fun `hiding series with no observations does not invent a zero`() {
        val detail = UsageDetail(null, listOf("14:00"), listOf(model("A", emptyMap())))
        compose.setContent { GqnTheme(darkTheme = false) { UsageTrend(detail) } }

        compose.onNode(hasText("A") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("今天 14:00，暂无 积分").assertExists()
        compose.onNodeWithText("类型").performClick()
        listOf("输入", "缓存命中", "输出").forEach { name ->
            compose.onNode(hasText(name) and hasClickAction()).performClick()
        }
        compose.onNodeWithContentDescription("今天 14:00，暂无 积分").assertExists()
    }

    private fun model(name: String, series: Map<String, List<Double?>>) =
        ModelUsageEntry(name, name, null, null, series)
}
