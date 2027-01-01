"""Static integration checks. Actual Android resource signals need device testing."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / 'studio-engine/app/src/main/java/com/geverna/studio/engine'

class LocalMediaTests(unittest.TestCase):
    def test_preflight_before_lock(self):
        vm = (SRC/'HarnessViewModel.kt').read_text().split('internal fun run(\n', 1)[1]
        self.assertLess(vm.index('LocalMediaResources.refusalMessage'), vm.index('RunLock.tryAcquire'))
        self.assertLess(vm.index('RunLock.tryAcquire'), vm.index('busy = true'))

    def test_quick_image_refusal_visible(self):
        vm = (SRC/'HarnessViewModel.kt').read_text().split('internal fun startQuickImage(', 1)[1].split('fun runCanvas()', 1)[0]
        self.assertLess(vm.index('LocalMediaResources.refusalMessage'), vm.index('QuickImage.workflow'))
        self.assertIn('runCanvas()?.let { quickNotice = it }', vm)

    def test_thermal_monitor_cleanup(self):
        vm = (SRC/'HarnessViewModel.kt').read_text().split('internal fun run(\n', 1)[1]
        self.assertIn('LocalMediaPolicy.shouldStop', vm)
        self.assertIn('thermalStopped = true\n                            cancelRun()', vm)
        self.assertLess(vm.index('thermalMonitor?.cancel()'), vm.index('RunLock.release'))
        self.assertIn('kotlinx.coroutines.currentCoroutineContext().ensureActive()', vm)
        self.assertLess(vm.index('if (thermalStopped) {\n                    cancelled = true'), vm.index('val retry = label =='))
        self.assertIn('&& !cancelled', vm)
        self.assertIn('R.string.local_media_thermal_stopped', vm)

    def test_internal_api_preflight_does_not_enable_api(self):
        api = (SRC/'api/ApiCore.kt').read_text().split('fun run(p: Prepared', 1)[1]
        self.assertLess(api.index('LocalMediaResources.refusalMessage'), api.index('scope.async'))
        self.assertIn('RunLock.release(holder)', api)
        self.assertIn('fun enabled(ctx: Context): Boolean = false', (SRC/'api/ApiSettings.kt').read_text())

    def test_backend_remains_local(self):
        backend = (SRC/'Backend.kt').read_text()
        self.assertIn('http://127.0.0.1:$PORT', backend)
        self.assertIn('Proxy.NO_PROXY', backend)
        self.assertIn('UnixHttpConnection', backend)

    def test_device_readout_and_resources(self):
        resources = (SRC/'LocalMediaResources.kt').read_text()
        self.assertIn('manager::getMemoryInfo', resources)
        self.assertIn('currentThermalStatus', resources)
        sheet = (SRC/'ui/DeviceSheet.kt').read_text()
        self.assertIn('LocalMediaResources.read(context)', sheet)
        self.assertIn('local_media_not_guarantee', sheet)
        strings = ET.parse(ROOT/'studio-engine/app/src/main/res/values/strings.xml')
        names = [e.get('name') for e in strings.getroot() if e.get('name', '').startswith('local_media_')]
        self.assertEqual(len(names), 9)
        self.assertEqual(len(names), len(set(names)))

if __name__ == '__main__': unittest.main()
