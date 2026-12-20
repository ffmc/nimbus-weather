package app.nimbus.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.nimbus.R

val Inter = FontFamily(
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

private fun style(size: Int, weight: FontWeight = FontWeight.Normal, tracking: Double = 0.0, line: Int? = null) =
    TextStyle(
        fontFamily = Inter,
        fontWeight = weight,
        fontSize = size.sp,
        letterSpacing = tracking.em,
        lineHeight = (line ?: (size * 1.3).toInt()).sp,
    )

val NimbusTypography = Typography(
    displayLarge = style(104, FontWeight.Normal, -0.04, 108),
    displayMedium = style(56, FontWeight.Light, -0.03),
    headlineLarge = style(30, FontWeight.Medium, -0.02),
    headlineMedium = style(24, FontWeight.Medium, -0.01),
    headlineSmall = style(20, FontWeight.Medium, -0.01),
    titleLarge = style(20, FontWeight.Medium, -0.01),
    titleMedium = style(16, FontWeight.Medium),
    titleSmall = style(14, FontWeight.Medium),
    bodyLarge = style(16, line = 23),
    bodyMedium = style(14, line = 20),
    bodySmall = style(12, line = 16),
    labelLarge = style(14, FontWeight.Medium),
    labelMedium = style(12, FontWeight.Medium, 0.02),
    labelSmall = style(11, FontWeight.Medium, 0.06),
)
