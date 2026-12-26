package com.geverna.data.model

fun main() {
    val p = DeepSeekCapabilities
    val url = "https://api.deepseek.com/"
    val tests = listOf(
        p.officialEndpoint(url), p.officialEndpoint("https://api.deepseek.com/v1"),
        !p.officialEndpoint("http://api.deepseek.com"), !p.officialEndpoint("https://api.deepseek.com.evil.example"),
        !p.officialEndpoint("https://api.deepseek.com@evil.example"), !p.officialEndpoint("https://api.deepseek.com:8443"),
        !p.officialEndpoint("https://api.deepseek.com/anthropic"), !p.officialEndpoint("https://api.deepseek.com/?x=1"),
        p.vision(url,"deepseek-flash") == true, p.vision(url,"deepseek-v4-flash-vision-exp") == true,
        p.vision(url,"deepseek-v4-pro") == false, p.vision(url,"unknown") == null,
        p.vision("https://proxy.example", "deepseek-flash") == null,
        p.contextTokens(url,"deepseek-flash") == 1000000, p.contextTokens(url,"deepseek-v4-pro") == 1000000,
        p.contextTokens(url,"unknown") == null, p.effort(ThinkingEffort.MINIMAL) == "low",
        p.effort(ThinkingEffort.LOW) == "low", p.effort(ThinkingEffort.MEDIUM) == "high",
        p.effort(ThinkingEffort.HIGH) == "high", p.effort(ThinkingEffort.MAX) == "max",
        p.outputCap(null) == null, p.outputCap(0) == null, p.outputCap(400000) == 393216, p.outputCap(8192) == 8192,
        p.defaultOutputReserve(false,null) == 8192, p.defaultOutputReserve(true,"high") == 65536, p.defaultOutputReserve(true,"max") == 131072,
        p.thinkingEnabled(true,false), !p.thinkingEnabled(false,false), !p.thinkingEnabled(true,true)
    )
    tests.forEachIndexed { i, result -> check(result) { "Check ${i+1} failed" } }
    println("DeepSeek capabilities: ${tests.size}/${tests.size} PASS")
}
