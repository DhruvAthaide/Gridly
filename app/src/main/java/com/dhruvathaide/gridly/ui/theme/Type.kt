package com.dhruvathaide.gridly.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.dhruvathaide.gridly.R

/** Titillium Web (SIL OFL, see assets/licenses). Its digits share one width, so timings don't jitter. */
val Titillium = FontFamily(
    Font(R.font.titillium_regular, FontWeight.Normal),
    Font(R.font.titillium_semibold, FontWeight.Medium),
    Font(R.font.titillium_semibold, FontWeight.SemiBold),
    Font(R.font.titillium_bold, FontWeight.Bold),
    Font(R.font.titillium_black, FontWeight.Black)
)

private fun style(weight: FontWeight, size: TextUnit, line: TextUnit, spacing: TextUnit): TextStyle =
    TextStyle(fontFamily = Titillium, fontWeight = weight, fontSize = size, lineHeight = line, letterSpacing = spacing)

val F1Typography = Typography(
    displayLarge = style(FontWeight.Black, 44.sp, 48.sp, (-0.5).sp),
    displayMedium = style(FontWeight.Bold, 32.sp, 38.sp, 0.sp),
    displaySmall = style(FontWeight.Bold, 24.sp, 30.sp, 0.sp),
    headlineLarge = style(FontWeight.Black, 30.sp, 36.sp, 0.sp),
    headlineMedium = style(FontWeight.Bold, 26.sp, 32.sp, 0.sp),
    headlineSmall = style(FontWeight.Bold, 22.sp, 28.sp, 0.sp),
    titleLarge = style(FontWeight.Bold, 20.sp, 26.sp, 0.sp),
    titleMedium = style(FontWeight.SemiBold, 16.sp, 22.sp, 0.1.sp),
    titleSmall = style(FontWeight.SemiBold, 14.sp, 20.sp, 0.1.sp),
    bodyLarge = style(FontWeight.Normal, 16.sp, 24.sp, 0.2.sp),
    bodyMedium = style(FontWeight.Normal, 14.sp, 20.sp, 0.2.sp),
    bodySmall = style(FontWeight.Normal, 12.sp, 17.sp, 0.2.sp),
    labelLarge = style(FontWeight.Bold, 14.sp, 18.sp, 0.4.sp),
    labelMedium = style(FontWeight.Bold, 12.sp, 16.sp, 1.sp),
    labelSmall = style(FontWeight.SemiBold, 11.sp, 15.sp, 0.8.sp)
)
