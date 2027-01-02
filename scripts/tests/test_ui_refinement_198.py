"""Static source and Aurora palette checks; not a Compose instrumentation test."""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HOST = ROOT/'app/src/main/kotlin/com/geverna/presentation'
STUDIO = ROOT/'studio-engine/app/src/main/java/com/geverna/studio/engine'
RES = ROOT/'studio-engine/app/src/main/res'

def contrast(a, b):
    def lum(hex):
        c = [int(hex[i:i+2], 16)/255 for i in (0,2,4)]
        c = [x/12.92 if x <= .04045 else ((x+.055)/1.055)**2.4 for x in c]
        return sum(x*y for x,y in zip(c,(.2126,.7152,.0722)))
    x,y = sorted((lum(a),lum(b)))
    return (y+.05)/(x+.05)

class UiRefinement198(unittest.TestCase):
    def test_theme_content_color(self):
        self.assertIn('LocalContentColor provides colorScheme.onSurface', (HOST/'theme/Theme.kt').read_text())
        self.assertIn('LocalContentColor provides scheme.onSurface', (STUDIO/'ui/Theme.kt').read_text())
    def test_brush_panel_content_color(self):
        self.assertIn('LocalContentColor provides MaterialTheme.colorScheme.onSurface', (HOST/'common/AuroraComponents.kt').read_text())
        self.assertIn('contentColor = MaterialTheme.colorScheme.onSurface', (HOST/'common/AuroraPage.kt').read_text())
        self.assertEqual((STUDIO/'ui/Studio.kt').read_text().count('color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface'),3)
    def test_about_wordmark(self):
        self.assertRegex((HOST/'ui/setting/AboutScreen.kt').read_text(),r'Text\(stringResource\(R.string.app_name\), style = MaterialTheme.typography.headlineMedium,\s*color = MaterialTheme.colorScheme.onSurface\)')
    def test_palette_text_contrast(self):
        text=(HOST/'theme/Color.kt').read_text()
        palette=dict(re.findall(r'val (\w+) = Color\(0xFF([0-9A-F]{6})\)',text))
        for mode in ('Light','Dark'):
            for role in ('background','surface','surfaceContainerLow','surfaceContainer','surfaceContainerHigh','surfaceContainerHighest'):
                for fg in ('onSurface','onSurfaceVariant'):
                    with self.subTest(mode=mode,fg=fg,bg=role):
                        self.assertGreaterEqual(contrast(palette[fg+mode],palette[role+mode]),4.5)
            self.assertGreaterEqual(contrast(palette['onPrimaryContainer'+mode],palette['primaryContainer'+mode]),4.5)
    def test_simple_locales(self):
        labels={'values':'Simple','values-ja':'シンプル','values-ko':'간단','values-ru':'Простой','values-zh':'简易'}
        for folder,label in labels.items():
            root=ET.parse(RES/folder/'strings.xml').getroot()
            self.assertEqual(root.find("string[@name='view_nodes']").text,label)
            self.assertEqual(root.find("string[@name='view_ask_nodes']").text,label)
            self.assertTrue(root.find("string[@name='view_graph']").text)
    def test_existing_view_ids_and_actions(self):
        canvas=(STUDIO/'canvas/CanvasScreen.kt').read_text()
        self.assertIn('StudioModeTabs(picked, go)',canvas)
        self.assertIn('if (!active) onPick(view)',canvas)
        self.assertIn('if (sideways && mainView.isCanvas)',canvas)
        self.assertIn('viewsAndModel()',canvas)
        self.assertIn('onClick = onModels',canvas)
        prefs=(STUDIO/'Prefs.kt').read_text()
        self.assertIn('MODELS, FLOWS, RESULTS, NODES, GRAPH;',prefs)
    def test_gallery_adaptive(self):
        text=(STUDIO/'ui/ResultsScreen.kt').read_text()
        self.assertIn('GridCells.Adaptive(RESULT_THUMB_MIN)',text)
        self.assertIn('internal val RESULT_THUMB_MIN = 100.dp',text)
    def test_release_metadata(self):
        gradle=(ROOT/'app/build.gradle.kts').read_text()
        self.assertIn('versionName = "1.10.2"',gradle)
        self.assertIn('versionCode = 145',gradle)
        self.assertIn('Geverna-1.10.2-studio-arm64.apk',(ROOT/'.github/workflows/built-in-studio.yml').read_text())

if __name__=='__main__': unittest.main()
