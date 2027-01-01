"""Static regression checks for Cloudflare output and shared Markdown tables."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "app/src/main/kotlin/com/geverna"

class ChatCompletionTablesTests(unittest.TestCase):
    def test_table_header_and_rows_wrap(self):
        source = (SRC / "presentation/ui/chat/ChatMarkdown.kt").read_text()
        table = source.split("table = { model ->", 1)[1].split("paragraph = { model ->", 1)[0]
        for name in ("MarkdownTableHeader(", "MarkdownTableRow("):
            part = table.split(name, 1)[1].split(")", 1)[0]
            self.assertIn("maxLines = Int.MAX_VALUE", part)
            self.assertIn("overflow = TextOverflow.Clip", part)
            self.assertIn("verticalAlignment = Alignment.Top", part)

    def test_output_cap_shared_with_context(self):
        source = (SRC / "data/context/OutputTokenBudget.kt").read_text()
        self.assertIn("CLOUDFLARE_LLAMA_33_OUTPUT_TOKENS = 4_096", source)
        self.assertIn("CLOUDFLARE_DEFAULT_OUTPUT_TOKENS = 1_024", source)
        self.assertIn("OutputTokenBudget.hostedOutputCap(platform) ?: if (isCloudflareWorkersAi(platform.apiUrl))", source)
        self.assertIn("return resolvedOutputTokenCap(platform, hasTools) ?: OutputTokenBudget.DEFAULT_HOSTED_OUTPUT_TOKENS", source)

    def test_length_and_content_filter_not_success(self):
        source = (SRC / "data/agent/provider/ProviderAdapters.kt").read_text()
        self.assertIn('finishReason == "length"', source)
        self.assertIn('finishReason == "content_filter"', source)
        self.assertIn("maxTokens = resolvedOutputTokenCap(platform, tools.isNotEmpty())", source)
        self.assertIn("The reply may be incomplete.", source)

    def test_cloudflare_settings_use_hosted_budget(self):
        screen = (SRC / "presentation/ui/setting/PlatformSettingScreen.kt").read_text()
        vm = (SRC / "presentation/ui/setting/PlatformSettingViewModel.kt").read_text()
        self.assertIn("isCloudflareWorkersAi(platformData.apiUrl)", screen)
        self.assertIn("resolvedOutputTokenCap(platformData)", screen)
        self.assertIn("maxTokens?.coerceIn(MIN_MAX_TOKENS, 8_192)", vm)

if __name__ == "__main__":
    unittest.main()
