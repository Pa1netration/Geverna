package com.geverna.data.dto

import com.geverna.data.model.DynamicTheme
import com.geverna.data.model.ThemeMode

data class ThemeSetting(
    val dynamicTheme: DynamicTheme = DynamicTheme.OFF,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)
