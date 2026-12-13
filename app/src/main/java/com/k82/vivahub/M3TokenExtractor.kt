package com.k82.vivahub

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import com.google.android.material.color.MaterialColors
import org.json.JSONObject

object M3TokenExtractor {
    fun buildTokensJson(context: Context): String {
        val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        fun hex(attr: Int, fallback: Int): String {
            val color = MaterialColors.getColor(context, attr, fallback)
            return String.format("#%06X", 0xFFFFFF and color)
        }

        val json = JSONObject().apply {
            put("isDark", isDark)
            put("primary", hex(com.google.android.material.R.attr.colorPrimary, if (isDark) 0xFF7CD0FF.toInt() else 0xFF00658B.toInt()))
            put("onPrimary", hex(com.google.android.material.R.attr.colorOnPrimary, if (isDark) 0xFF00344A.toInt() else Color.WHITE))
            put("primaryContainer", hex(com.google.android.material.R.attr.colorPrimaryContainer, if (isDark) 0xFF004C69.toInt() else 0xFFC4E7FF.toInt()))
            put("onPrimaryContainer", hex(com.google.android.material.R.attr.colorOnPrimaryContainer, if (isDark) 0xFFC4E7FF.toInt() else 0xFF001E2C.toInt()))
            put("secondaryContainer", hex(com.google.android.material.R.attr.colorSecondaryContainer, if (isDark) 0xFF354A57.toInt() else 0xFFD2E5F4.toInt()))
            put("onSecondaryContainer", hex(com.google.android.material.R.attr.colorOnSecondaryContainer, if (isDark) 0xFFD2E5F4.toInt() else 0xFF0B1E29.toInt()))
            put("surface", hex(com.google.android.material.R.attr.colorSurface, if (isDark) 0xFF101417.toInt() else 0xFFF7F9FC.toInt()))
            put("surfaceDim", hex(com.google.android.material.R.attr.colorSurfaceDim, if (isDark) 0xFF0B0F12.toInt() else 0xFFD7DADF.toInt()))
            put("surfaceContainerLowest", hex(com.google.android.material.R.attr.colorSurfaceContainerLowest, if (isDark) 0xFF0B0F12.toInt() else Color.WHITE))
            put("surfaceContainerLow", hex(com.google.android.material.R.attr.colorSurfaceContainerLow, if (isDark) 0xFF181C20.toInt() else 0xFFF1F4F7.toInt()))
            put("surfaceContainer", hex(com.google.android.material.R.attr.colorSurfaceContainer, if (isDark) 0xFF1C2024.toInt() else 0xFFEBEEF2.toInt()))
            put("surfaceContainerHigh", hex(com.google.android.material.R.attr.colorSurfaceContainerHigh, if (isDark) 0xFF262A2E.toInt() else 0xFFE5E8EC.toInt()))
            put("surfaceContainerHighest", hex(com.google.android.material.R.attr.colorSurfaceContainerHighest, if (isDark) 0xFF313539.toInt() else 0xFFE0E3E7.toInt()))
            put("onSurface", hex(com.google.android.material.R.attr.colorOnSurface, if (isDark) 0xFFE0E3E7.toInt() else 0xFF181C20.toInt()))
            put("onSurfaceVariant", hex(com.google.android.material.R.attr.colorOnSurfaceVariant, if (isDark) 0xFFC1C7CE.toInt() else 0xFF41484D.toInt()))
            put("outline", hex(com.google.android.material.R.attr.colorOutline, if (isDark) 0xFF8B9198.toInt() else 0xFF71787E.toInt()))
            put("outlineVariant", hex(com.google.android.material.R.attr.colorOutlineVariant, if (isDark) 0xFF41484D.toInt() else 0xFFC1C7CE.toInt()))
            put("error", hex(androidx.appcompat.R.attr.colorError, if (isDark) 0xFFFFB4AB.toInt() else 0xFFBA1A1A.toInt()))
        }
        return json.toString()
    }
}
