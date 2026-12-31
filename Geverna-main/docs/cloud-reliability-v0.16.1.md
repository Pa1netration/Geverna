# Geverna 0.16.1 — cloud reliability hotfix

Baseline: 0.16.0. Application ID `com.geverna.ai`, namespace `com.geverna`, database schemas, model catalog and signing workflow are unchanged. Version code 41.

## Diagnosis

Nine relevant files (network client and adapters, resolver, repository, token budget, vault, network DI) are byte-for-byte equivalent between 0.15.1 and 0.16.0 after normalizing the namespace. These defects predate rebranding. The reported Groq request was 10,415 tokens against an 8,000 TPM account limit. The previous reasoning output reservation was 8,192. A prematurely closed HTTP response may come from the provider or network; its remote cause has not been established.

## Changes

- The composer Off mode returns before any tool discovery, including current_date and read_url. Auto uses explicit MCP connection name/alias or `/plugin`; manual only resolves the selected connection. Global MCP chat consent is authoritative even for old profile bindings. Explicit web-search/date/URL requests retain relevant built-in or profile-bound tools. Direct MCP execution is unchanged.
- Bare greetings in Auto/Off receive a standalone context. Historical turns associated with disallowed tool calls are excluded from provider input, including legacy timeline markers with missing trace records. Their stored messages remain untouched. Old raw tool outcomes are not automatically injected. Existing checkpoints are bypassed when history is filtered. Follow-up requests that need a plugin must explicitly name it or select Manual mode.
- Groq GPT-OSS uses a conservative 1,536 output-token cap (a lower configured value wins), a 7,000 estimated request budget and an 8 KiB model-visible per-tool output bound. Other Groq model budgets are unchanged. This is a conservative app policy for the reported 8k limit, not a dynamic provider quota or guarantee. Multiple requests can still exceed TPM.
- Cloudflare endpoints saved with the OpenAI profile type use Chat Completions. OpenAI-compatible and Groq transports decode JSON non-streaming replies, accept SSE `data:` without requiring a space, and report missing terminal events as incomplete streams instead of silently claiming completion. No blind replay after a disconnected generation is added.
- About already contained no upstream promotion. GPL text and provenance are now separate dialogs in the legal section. Copyright/source notices and third-party licenses remain in the distribution; they are not product branding.

## Validation

Host Kotlin routing smoke checks: 18/18 passed. Existing Python packaging tests: 18/18 passed. New Android/JVM tests for routing, Groq budgets, JSON HTTP replies, incomplete streams and Cloudflare greeting isolation are included. The Gradle wrapper could not obtain its distribution because DNS/network access is unavailable (`UnknownHostException: services.gradle.org`); Android compilation and live API testing remain unverified. The source archive contains no credentials.

To repeat the standalone routing checks on a host with Kotlin:

```sh
kotlinc app/src/main/kotlin/com/geverna/data/agent/tool/PluginRoutingPolicy.kt scripts/tests/PluginRoutingSmoke.kt -include-runtime -d /tmp/geverna-routing.jar
java -jar /tmp/geverna-routing.jar
python -m unittest discover -s scripts/tests -q
```

On an Android build environment, run `./gradlew :app:testDebugUnitTest :app:assembleDebug` when dependencies are available. Install the signed APK over 0.16.0; do not uninstall. Test fresh and old Cloudflare chats with Auto and Off, explicit enabled/disabled MCP, Groq GPT-OSS with and without MCP, other providers, streaming and non-streaming, local inference, direct tools and license UI. A manual retry may incur provider usage; do not replay a remote write without checking its outcome.
