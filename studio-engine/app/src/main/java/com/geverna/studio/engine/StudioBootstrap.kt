package com.geverna.studio.engine

import android.content.Context
import androidx.core.content.FileProvider

/** Only invoked in the Studio process; the host still owns the Application. */
object StudioBootstrap {
    @JvmStatic fun initialize(context: Context) {
        Onnx.telemetryOff()
        AppLanguage.start(context)
        SharedFiles.start(context)
    }
}
class StudioFileProvider : FileProvider()
