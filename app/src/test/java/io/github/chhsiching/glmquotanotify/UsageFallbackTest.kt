package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.statistics.HourlyDay
import io.github.chhsiching.glmquotanotify.statistics.hourlyDistribution
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Test

class UsageFallbackTest {
    @Test
    fun `aligned series do not establish missing model totals`() = runTest {
        val api = FakeGlmApi(ScenarioReader.readResource("normal"))
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"modelUsage":{"xTime":["14:00","15:00"],"modelDataList":[
              {"modelName":"Example","totalTokensUsage":["200",1000],"totalCreditsUsage":[15,30]}
            ]}}}
        """.trimIndent())

        val detail = (api.usageDetailToday("2026-11-26 14:00:00", "2026-11-26 16:00:00") as GlmResult.Ok).value
        assertThat(detail.perModel.single().totalTokens).isNull()
        assertThat(detail.perModel.single().totalCredits).isNull()
    }

    @Test
    fun `complete credit splits provide the hourly distribution`() = runTest {
        val api = FakeGlmApi(ScenarioReader.readResource("normal"))
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"modelUsage":{"xTime":["00:00","01:00"],"modelDataList":[
              {"modelName":"Example","cachedInputCreditsUsage":[2,5],
               "uncachedInputCreditsUsage":[5,11],"outputCreditsUsage":[7,17]}
            ]}}}
        """.trimIndent())
        val detail = (api.usageDetailToday("2026-11-23 00:00:00", "2026-11-23 01:59:59") as GlmResult.Ok).value
        val day = HourlyDay(LocalDate.of(2026, 11, 23), 1, detail)
        val distribution = hourlyDistribution(listOf(day))

        assertThat(distribution.credits.take(2)).containsExactly(14.0, 33.0).inOrder()
        assertThat(detail.perModel.single().totalCredits).isNull()
    }

    @Test
    fun `alternate and split token series provide missing model usage`() = runTest {
        val api = FakeGlmApi(ScenarioReader.readResource("normal"))
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"modelUsage":{"xTime":["00:00","01:00"],"modelDataList":[
              {"modelName":"Alternate","tokensUsage":[100,200]},
              {"modelName":"Split","cachedInputTokensUsage":[1,2],
               "uncachedInputTokensUsage":[3,4],"outputTokensUsage":[5,6]}
            ]}}}
        """.trimIndent())
        val detail = (api.usageDetailToday("2026-11-23 00:00:00", "2026-11-23 01:59:59") as GlmResult.Ok).value

        assertThat(detail.perModel.map { it.totalTokens }).containsExactly(null, null)
        assertThat(detail.perModel[1].series["totalTokensUsage"]).containsExactly(9.0, 12.0).inOrder()
    }

    @Test
    fun `billing buckets are not counted as models`() = runTest {
        val api = FakeGlmApi(ScenarioReader.readResource("normal"))
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"modelUsage":{"xTime":["00:00"],"modelDataList":[
              {"modelName":"Real model","totalCreditsUsage":[9]},
              {"modelCode":"outputTokens","modelName":"Output bucket","totalCreditsUsage":[9]},
              {"modelName":"缓存","totalCreditsUsage":[9]}
            ]}}}
        """.trimIndent())
        val detail = (api.usageDetailToday("2026-11-23 00:00:00", "2026-11-23 00:59:59") as GlmResult.Ok).value
        val day = HourlyDay(LocalDate.of(2026, 11, 23), 0, detail)
        val distribution = hourlyDistribution(listOf(day))

        assertThat(detail.perModel.map { it.modelName }).containsExactly("Real model")
        assertThat(distribution.credits[0]).isEqualTo(9.0)
    }

    @Test
    fun `zero totals take precedence while incomplete usage remains unknown`() = runTest {
        val api = FakeGlmApi(ScenarioReader.readResource("normal"))
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"modelUsage":{"xTime":["00:00","01:00"],"modelDataList":[
              {"modelName":"Zero","totalTokens":0,"totalCredits":0,"totalTokensUsage":[0,0],
               "tokensUsage":[100,200],"totalCreditsUsage":[0,0],"cachedInputCreditsUsage":[8,8],
               "uncachedInputCreditsUsage":[8,8],"outputCreditsUsage":[8,8]},
              {"modelName":"Partial","totalTokensUsage":[null,15],"totalCreditsUsage":[7,null],
               "cachedInputCreditsUsage":[1,1],"uncachedInputCreditsUsage":[2,2],"outputCreditsUsage":[3,3]},
              {"modelName":"Split partial","cachedInputCreditsUsage":[1,null],
               "uncachedInputCreditsUsage":[2,2],"outputCreditsUsage":[3,3]},
              {"modelName":"Missing split","cachedInputCreditsUsage":[1,2],"outputCreditsUsage":[3,4]},
              {"modelName":"Misaligned","totalCreditsUsage":[1,2,3],"totalTokensUsage":[4,5,6]},
              {"modelName":"Explicit","totalCredits":77,"totalTokens":555,
               "totalCreditsUsage":[1,2],"totalTokensUsage":[4,5]}
            ]}}}
        """.trimIndent())
        val rows = (api.usageDetailToday("2026-11-23 00:00:00", "2026-11-23 01:59:59") as GlmResult.Ok).value.perModel

        assertThat(rows[0].totalCredits).isEqualTo(0.0)
        assertThat(rows[0].totalTokens).isEqualTo(0.0)
        assertThat(rows[0].series["totalTokensUsage"]).isEqualTo(listOf(0.0, 0.0))
        assertThat(rows[0].series["totalCreditsUsage"]).isEqualTo(listOf(0.0, 0.0))
        assertThat(rows[1].totalTokens).isNull()
        assertThat(rows[1].totalCredits).isNull()
        assertThat(rows[1].series["totalCreditsUsage"]).isEqualTo(listOf(7.0, null))
        assertThat(rows[2].totalCredits).isNull()
        assertThat(rows[2].series["totalCreditsUsage"]).isEqualTo(listOf(6.0, null))
        assertThat(rows[3].totalCredits).isNull()
        assertThat(rows[3].series["totalCreditsUsage"]).isNull()
        assertThat(rows[4].totalCredits).isNull()
        assertThat(rows[4].totalTokens).isNull()
        assertThat(rows[5].totalCredits).isEqualTo(77.0)
        assertThat(rows[5].totalTokens).isEqualTo(555.0)
    }

    @Test
    fun `missing or duplicate time labels cannot produce combined buckets`() = runTest {
        val api = FakeGlmApi(ScenarioReader.readResource("normal"))
        for (axis in listOf("[null,\"01:00\"]", "[\"00:00\",\"00:00\"]", "[]")) {
            api.script(GlmCall.USAGE_DETAIL_TODAY, """
                {"code":200,"data":{"modelUsage":{"xTime":$axis,"modelDataList":[
                  {"modelName":"Example","cachedInputTokensUsage":[1,2],
                   "uncachedInputTokensUsage":[1,2],"outputTokensUsage":[2,1],
                   "cachedInputCreditsUsage":[1,2],"uncachedInputCreditsUsage":[1,2],"outputCreditsUsage":[2,1]}
                ]}}}
            """.trimIndent())
            val row = (api.usageDetailToday("2026-11-23 00:00:00", "2026-11-23 01:59:59") as GlmResult.Ok).value.perModel.single()
            assertThat(row.series["totalTokensUsage"]).isNull()
            assertThat(row.series["totalCreditsUsage"]).isNull()
        }
    }

    @Test
    fun `bucket-only model data stays unknown and mcp rows are not models`() = runTest {
        val api = FakeGlmApi(ScenarioReader.readResource("normal"))
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"modelUsage":{"xTime":["00:00"],"modelDataList":[
              {"modelCode":"cached_input","totalCreditsUsage":[9]}
            ]}}}
        """.trimIndent())
        val modelDetail = (api.usageDetailToday("2026-11-23 00:00:00", "2026-11-23 00:59:59") as GlmResult.Ok).value
        val day = HourlyDay(LocalDate.of(2026, 11, 23), 0, modelDetail)
        assertThat(modelDetail.perModel).isEmpty()
        assertThat(hourlyDistribution(listOf(day)).credits[0]).isNull()

        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"mcpUsage":{"xTime":["00:00"],"mcpDataList":[
              {"mcpCode":"output","mcpName":"Tool","creditsUsage":[9]}
            ]}}}
        """.trimIndent())
        val mcpDetail = (api.usageDetailToday("2026-11-23 00:00:00", "2026-11-23 00:59:59") as GlmResult.Ok).value
        assertThat(mcpDetail.perModel).isEmpty()
        assertThat(mcpDetail.xTime).containsExactly("00:00")
    }

    @Test
    fun `a sparse seven day response cannot establish model totals`() = runTest {
        val api = FakeGlmApi(ScenarioReader.readResource("normal"))
        api.script(GlmCall.USAGE_DETAIL_DAYS, """
            {"code":200,"data":{"modelUsage":{"periodTypes":["day"],
             "xTime":["2026-11-20","2026-11-26"],"modelDataList":[
              {"modelName":"Example","totalTokensUsage":[200,1000],"totalCreditsUsage":[15,30]}
            ]}}}
        """.trimIndent())
        val detail = (api.usageDetailDays("2026-11-20 00:00:00", "2026-11-26 23:59:59") as GlmResult.Ok).value

        assertThat(detail.perModel.single().totalTokens).isNull()
        assertThat(detail.perModel.single().totalCredits).isNull()
    }

    @Test
    fun `misaligned split series do not create known buckets`() = runTest {
        val api = FakeGlmApi(ScenarioReader.readResource("normal"))
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"modelUsage":{"xTime":["00:00","01:00"],"modelDataList":[
              {"modelName":"Split","cachedInputCreditsUsage":[1,2,99],
               "uncachedInputCreditsUsage":[3,4],"outputCreditsUsage":[5,6]},
              {"modelName":"Alternate","tokensUsage":[7,8,9]}
            ]}}}
        """.trimIndent())
        val detail = (api.usageDetailToday("2026-11-23 00:00:00", "2026-11-23 01:59:59") as GlmResult.Ok).value
        val distribution = hourlyDistribution(listOf(HourlyDay(LocalDate.of(2026, 11, 23), 1, detail)))

        assertThat(detail.perModel[0].series["totalCreditsUsage"]).isNull()
        assertThat(detail.perModel[1].series["totalTokensUsage"]).isNull()
        assertThat(distribution.credits.take(2)).isEqualTo(listOf(null, null))
    }
    @Test
    fun `blank model identities remain unknown without dropping usage rows`() = runTest {
        val api = FakeGlmApi(ScenarioReader.readResource("normal"))
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"modelUsage":{"xTime":["00:00"],"modelDataList":[
              {"modelName":"  ","modelCode":" GLM-A ","totalCreditsUsage":[5]},
              {"modelName":"\t","modelCode":"  ","totalCreditsUsage":[7]},
              {"modelName":" Example Model ","modelCode":" example-v1 ","totalCreditsUsage":[3]}
            ]}}}
        """.trimIndent())
        val rows = (api.usageDetailToday("2026-11-23 00:00:00", "2026-11-23 00:59:59") as GlmResult.Ok).value.perModel

        assertThat(rows).hasSize(3)
        assertThat(rows[0].modelName).isNull()
        assertThat(rows[0].modelCode).isEqualTo("GLM-A")
        assertThat(rows[1].modelName).isNull()
        assertThat(rows[1].modelCode).isNull()
        assertThat(rows[1].series["totalCreditsUsage"]).containsExactly(7.0)
        assertThat(rows[2].modelName).isEqualTo("Example Model")
        assertThat(rows[2].modelCode).isEqualTo("example-v1")
    }
}
