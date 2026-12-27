package br.com.cestinha.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Light/dark values behind the same color names. CestinhaTheme sets [isLight] and rebuilds the
 * tree (key(light)), so every existing `Surface` / `TextMuted` / `Accent` reference picks up the
 * active palette without touching call sites.
 */
object AppPalette { var isLight: Boolean = false }

private val DarkGround = Color(0xFF0A0D12)
private val DarkSurface = Color(0xFF131A24)
private val DarkSurfaceHigh = Color(0xFF1B2532)
private val DarkHairline = Color(0xFF26313F)
private val DarkText = Color(0xFFF4F7FA)
private val DarkTextMuted = Color(0xFF8E9BAB)
private val DarkAccent = Color(0xFFFF5C35)
private val DarkWin = Color(0xFF3DD68C)
private val DarkDanger = Color(0xFFFF6B6B)

private val LightGround = Color(0xFFF3F6FA)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurfaceHigh = Color(0xFFE7EDF4)
private val LightHairline = Color(0xFFCCD6E1)
private val LightText = Color(0xFF0D141C)
private val LightTextMuted = Color(0xFF57677A)
private val LightAccent = Color(0xFFC93A12)
private val LightWin = Color(0xFF0E8A55)
private val LightDanger = Color(0xFFC62828)

val Ground: Color get() = if (AppPalette.isLight) LightGround else DarkGround
val Surface: Color get() = if (AppPalette.isLight) LightSurface else DarkSurface
val SurfaceHigh: Color get() = if (AppPalette.isLight) LightSurfaceHigh else DarkSurfaceHigh
val Hairline: Color get() = if (AppPalette.isLight) LightHairline else DarkHairline
val Text: Color get() = if (AppPalette.isLight) LightText else DarkText
val TextMuted: Color get() = if (AppPalette.isLight) LightTextMuted else DarkTextMuted
val Accent: Color get() = if (AppPalette.isLight) LightAccent else DarkAccent
val Win: Color get() = if (AppPalette.isLight) LightWin else DarkWin
val Danger: Color get() = if (AppPalette.isLight) LightDanger else DarkDanger
