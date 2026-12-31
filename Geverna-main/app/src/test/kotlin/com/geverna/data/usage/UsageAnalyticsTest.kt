package com.geverna.data.usage
import org.junit.Test
import java.time.*
class UsageAnalyticsTest {
    private val zone = ZoneId.of("Asia/Kuala_Lumpur")
    private val day = LocalDate.of(2026,12,27)
    private fun row(date: LocalDate = day, provider: String = "p", model: String = "m", input: Int? = 100, cached: Int? = 50) = UsageRound(date.atStartOfDay(zone).toInstant().toEpochMilli(),provider,model,1000,100,input,20,cached)
    @Test fun todayBoundary() { check(filterUsage(listOf(row(day.minusDays(1)),row(),row(day.plusDays(1))),null,null,1,day,zone)==listOf(row())) }
    @Test fun sevenDays() { check(filterUsage(listOf(row(day.minusDays(6)),row(day.minusDays(7))),null,null,7,day,zone).size==1) }
    @Test fun allDates() { check(filterUsage(listOf(row(day.minusYears(1))),null,null,null,day,zone).size==1) }
    @Test fun providerFilter() { check(filterUsage(listOf(row(),row(provider="q")),"q",null,null,day,zone).single().provider=="q") }
    @Test fun modelIdentity() { check(filterUsage(listOf(row(),row(provider="q")),null,UsageModelKey("q","m"),null,day,zone).size==1) }
    @Test fun dailyGrouping() { check(dailyUsage(priceUsage(listOf(row(),row(day.minusDays(1))),emptyMap()),zone).keys.toList()==listOf(day.minusDays(1),day)) }
    @Test fun missingCost() { check(analyzeUsage(priceUsage(listOf(row()),emptyMap())).estimatedUsd==null) }
    @Test fun partialCoverage() { val s=analyzeUsage(priceUsage(listOf(row(),row(input=null,cached=null)),mapOf(UsageModelKey("p","m") to UsagePricing(1.0,0.5,1.0,1.0)))); check(s.priced==1 && s.usage.reportedRounds==1 && s.cacheRounds==1) }
    @Test fun weightedCache() { val s=analyzeUsage(priceUsage(listOf(row(input=100,cached=100),row(input=300,cached=0)),emptyMap())); check(s.cachePercent==25.0) }
    @Test fun throughput() { check(analyzeUsage(priceUsage(listOf(row(),row()),emptyMap())).throughput==20.0) }
    @Test fun csvEscape() { val csv=usageCsv(priceUsage(listOf(row(provider="=1+1",model="a,\"b")),emptyMap())); check(csv.contains("\"'=1+1\"") && csv.contains("\"a,\"\"b\"") && csv.endsWith(",,\r\n")) }
    @Test fun emptyReport() { check(usageCsv(emptyList()).lines().first().split(',')==usageReportFields); check(analyzeUsage(emptyList()).usage.reportedTotal==null) }
}
