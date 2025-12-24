package com.example.photoguardapp.utils

import android.content.Context
import android.graphics.Color
import androidx.core.content.ContextCompat
import com.example.photoguardapp.R

/**
 * Material You 동적 색상 시스템 헬퍼
 * 시스템 색상을 기반으로 앱 색상을 동적으로 조정
 */
object DynamicColorHelper {
    
    /**
     * 시스템 악센트 색상을 가져와서 앱 테마에 맞게 조정
     */
    fun getDynamicAccentColor(context: Context): Int {
        // Android 12+ (API 31+)에서 동적 색상 지원
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val systemAccent = getSystemAccentColor(context)
            // 밤하늘 테마에 맞게 조정 (크림색 톤 유지)
            return blendColors(systemAccent, ContextCompat.getColor(context, R.color.light_yellow_cream), 0.3f)
        }
        return ContextCompat.getColor(context, R.color.light_yellow_cream)
    }
    
    /**
     * 시스템 악센트 색상 가져오기
     */
    @Suppress("DEPRECATION")
    private fun getSystemAccentColor(context: Context): Int {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val resources = context.resources
            val identifier = resources.getIdentifier(
                "system_accent1_600",
                "color",
                "android"
            )
            if (identifier != 0) {
                resources.getColor(identifier, null)
            } else {
                ContextCompat.getColor(context, R.color.light_yellow_cream)
            }
        } else {
            ContextCompat.getColor(context, R.color.light_yellow_cream)
        }
    }
    
    /**
     * 두 색상을 블렌딩
     */
    private fun blendColors(color1: Int, color2: Int, ratio: Float): Int {
        val inverseRatio = 1.0f - ratio
        val r = (Color.red(color1) * ratio + Color.red(color2) * inverseRatio).toInt()
        val g = (Color.green(color1) * ratio + Color.green(color2) * inverseRatio).toInt()
        val b = (Color.blue(color1) * ratio + Color.blue(color2) * inverseRatio).toInt()
        return Color.rgb(r, g, b)
    }
    
    /**
     * 밤하늘 테마에 맞는 동적 색상 팔레트 생성
     */
    fun getNightSkyColorPalette(context: Context): NightSkyPalette {
        val accent = getDynamicAccentColor(context)
        return NightSkyPalette(
            accent = accent,
            accentNeon = lightenColor(accent, 0.2f),
            primary = ContextCompat.getColor(context, R.color.deep_navy),
            secondary = ContextCompat.getColor(context, R.color.blue_gray),
            tertiary = ContextCompat.getColor(context, R.color.light_blue)
        )
    }
    
    /**
     * 색상을 밝게 만들기
     */
    private fun lightenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
    
    data class NightSkyPalette(
        val accent: Int,
        val accentNeon: Int,
        val primary: Int,
        val secondary: Int,
        val tertiary: Int
    )
}

