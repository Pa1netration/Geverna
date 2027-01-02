"""Source integration checks; not Android UI rendering tests."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET
ROOT = Path(__file__).resolve().parents[2]
HOST = ROOT/'app/src/main/kotlin/com/geverna/presentation'

def read(path): return (HOST/path).read_text()

class RefinementTests(unittest.TestCase):
    def test_model_filters_and_actions(self):
        s=read('ui/setting/LocalModelsScreen.kt')
        self.assertIn('FlowRow(',s)
        for label in ('publicOnly','installedOnly','recommendedOnly','fitsDevice(item, it)','onDownload = { requestDownload(item.entry) }','onDelete = { viewModel.onDeleteClick(item.entry) }','viewModel.runBenchmark(item.entry)'): self.assertIn(label,s)
        s=read('ui/localmodel/LocalModelDownloadStatus.kt')
        self.assertIn('OutlinedButton(onClick = onBenchmark, enabled = benchmarkEnabled)',s)
        self.assertIn('onClick = onDelete',s)
    def test_device_metrics(self):
        s=read('ui/setting/LocalIntelligencePanel.kt')
        for label in ('it.availableRam.toDouble() / it.totalRam','if (it.totalRam > 0)','downloaded.toFloat() / state.items.size','!benchmark.running','Device-fit recommendations are estimates'): self.assertIn(label,s)
        s=read('common/RefinementMetrics.kt')
        self.assertIn('maxWidth < 260.dp || LocalDensity.current.fontScale > 1.3f',s)
        self.assertIn('MaterialTheme.colorScheme.onSurface',s)
        self.assertNotIn('TextOverflow.Ellipsis',s)
    def test_plugin_consent_and_actions(self):
        s=read('ui/setting/ToolConnectionsScreen.kt')
        for label in ('Switch(checked = enabled, enabled = eligible && actionsEnabled','if (checked) confirm = true','GlobalPluginAccess.setEnabled(context, connection, false)','GlobalPluginAccess.setEnabled(context, connection, true)','Allow plugin in AI Chat?','onOAuthClick','onDeleteClick','Confirm each remote action'): self.assertIn(label,s)
    def test_analytics_missing_values_and_exports(self):
        s=read('ui/setting/UsageAnalyticsDialog.kt')
        for label in ('priceUsage(filterUsage','analyzeUsage(filtered)','dailyUsage(filtered','filtered.drop(page * 20).take(20)','number(r.inputTokens?.toLong())','number(r.outputTokens?.toLong())','?: "Unavailable"','export(false, false)','export(true, false)','export(false, true)','export(true, true)','timestampFormat.format','systemBarsPadding()'): self.assertIn(label,s)
        self.assertNotIn('Unavailable%',s)
    def test_charge_confirmation_routes(self):
        s=read('ui/studio/ImageStudioScreen.kt')
        self.assertEqual(s.count('viewModel.generate('),1)
        self.assertIn('if (chargePolicy.needsConfirmation) { dontAskAgain = false; confirm = true }',s)
        self.assertIn('else startGeneration()',s)
        confirm=s.split('    if (confirm) AlertDialog',1)[1].split('    if (delete)',1)[0]
        self.assertIn('if (canGenerate)',confirm)
        self.assertIn('chargePolicy.proceed(dontAskAgain)',confirm)
        self.assertIn('if (dontAskAgain) chargePrefs.edit().putBoolean("dont_ask_again", true)',confirm)
        self.assertIn('Text("Proceed")',confirm)
        self.assertIn('Text("Don\'t ask again"',confirm)
        self.assertIn('dismissButton = { TextButton(onClick = { confirm = false; dontAskAgain = false }) { Text("Cancel") } }',confirm)
        self.assertEqual(confirm.count('startGeneration()'),1)
        self.assertIn('chargePrefs.edit().remove("dont_ask_again")',s)
        self.assertIn('var key by remember(model)',s)
        self.assertIn('var sessionAcknowledged by rememberSaveable',s)
    def test_backup_excludes_consent(self):
        for name,n in [('backup_rules.xml',1),('data_extraction_rules.xml',2)]:
            root=ET.parse(ROOT/'app/src/main/res/xml'/name)
            self.assertEqual(len(root.findall('.//exclude[@path="cloud_image_charge_notice_v1.xml"]')),n)
    def test_release(self):
        gradle=(ROOT/'app/build.gradle.kts').read_text()
        self.assertIn('versionName = "1.10.2"',gradle)
        self.assertIn('versionCode = 144',gradle)
        self.assertIn('Build ${BuildConfig.VERSION_CODE}',read('ui/setting/AboutScreen.kt'))
        self.assertIn('build ${it.versionCode}',read('ui/setting/AppUpdateSection.kt'))
        self.assertIn('--title "Geverna $VERSION (build $CODE)"',(ROOT/'.github/workflows/built-in-studio.yml').read_text())
if __name__=='__main__': unittest.main()
