package com.geverna.studio.engine

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/** All Studio-owned writable paths are below their own subdirectory. */
private const val ROOT = "geverna_studio"
val Context.studioFilesDir: File get() = File(filesDir, ROOT).apply { mkdirs() }
val Context.studioCacheDir: File get() = File(cacheDir, ROOT).apply { mkdirs() }
val Context.studioNoBackupFilesDir: File get() = File(noBackupFilesDir, ROOT).apply { mkdirs() }
fun Context.studioExternalFilesDir(type: String?): File? = getExternalFilesDir(null)?.let { base ->
    File(base, ROOT).let { if (type == null) it else File(it, type) }.apply { mkdirs() }
}
fun Context.studioPrefs(name: String, mode: Int): SharedPreferences =
    getSharedPreferences("geverna_studio_" + name, mode)
