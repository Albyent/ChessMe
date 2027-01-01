package com.chessme.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chessme.core.coach.MoveClassification
import com.chessme.core.database.AppPreferences
import com.chessme.core.database.AppThemeId
import com.chessme.core.database.BoardPaletteId
import com.chessme.core.database.DuotoneSwatch
import com.chessme.core.designsystem.R

@OptIn(ExperimentalTextApi::class)
val NewsreaderFontFamily = FontFamily(
    Font(
        resId = R.font.newsreader,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.newsreader,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    )
)

@OptIn(ExperimentalTextApi::class)
val InstrumentSansFontFamily = FontFamily(
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    )
)

@OptIn(ExperimentalTextApi::class)
val JetBrainsMonoFontFamily = FontFamily(
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    )
)

@Immutable
data class BoardColors(
    val lightSquare: Color,
    val darkSquare: Color,
    val lastMoveLight: Color,
    val lastMoveDark: Color,
    val selectedSquare: Color,
    val legalDot: Color,
    val checkHighlight: Color
)

@Immutable
data class MoveQualityColors(
    val brilliantBg: Color = Color(0xFF1BACA6),
    val brilliantFg: Color = Color(0xFF1F1B16),
    val greatBg: Color = Color(0xFF5C8BB0),
    val greatFg: Color = Color(0xFF1F1B16),
    val bestBg: Color = Color(0xFF6D9444),
    val bestFg: Color = Color(0xFF1F1B16),
    val bookBg: Color = Color(0xFFA88865),
    val bookFg: Color = Color(0xFF1F1B16),
    val inaccuracyBg: Color = Color(0xFFF0C15C),
    val inaccuracyFg: Color = Color(0xFF1F1B16),
    val mistakeBg: Color = Color(0xFFE58F2A),
    val mistakeFg: Color = Color(0xFF1F1B16),
    val blunderBg: Color = Color(0xFFB93835),
    val blunderFg: Color = Color(0xFFFDFBF7)
) {
    fun colorsFor(c: MoveClassification): Pair<Color, Color> = when (c) {
        MoveClassification.BRILLIANT -> brilliantBg to brilliantFg
        MoveClassification.GREAT -> greatBg to greatFg
        MoveClassification.BEST -> bestBg to bestFg
        MoveClassification.BOOK -> bookBg to bookFg
        MoveClassification.GOOD -> Color(0xFF7B9A6D) to Color(0xFF1F1B16)
        MoveClassification.INACCURACY -> inaccuracyBg to inaccuracyFg
        MoveClassification.MISTAKE -> mistakeBg to mistakeFg
        MoveClassification.BLUNDER, MoveClassification.MISSED_WIN -> blunderBg to blunderFg
    }
}

@Immutable
data class ChessMePalette(
    val themeId: AppThemeId,
    val isDark: Boolean,
    val pageBackground: Color,
    val cardSurface: Color,
    val raisedSurface: Color,
    val hairline: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val primaryButtonBg: Color,
    val primaryButtonFg: Color,
    val positive: Color,
    val negative: Color,
    val board: BoardColors,
    val moveQuality: MoveQualityColors = MoveQualityColors(),
    val evalBarDark: Color = if (isDark) Color(0xFF23252B) else Color(0xFF211F1D),
    val evalBarLight: Color = if (isDark) Color(0xFFECEAE4) else Color(0xFFFDFBF7),
    val onEvalBarDark: Color = Color(0xFFFAF9F6),
    val onEvalBarLight: Color = Color(0xFF171717)
)

fun boardColorsFor(palette: BoardPaletteId): BoardColors = when (palette) {
    BoardPaletteId.SAGE -> BoardColors(
        lightSquare = Color(0xFFECE8D9),
        darkSquare = Color(0xFF769656),
        lastMoveLight = Color(0xFFE6DF9A),
        lastMoveDark = Color(0xFFBAC359),
        selectedSquare = Color(0xFF2A5C45).copy(alpha = 0.35f),
        legalDot = Color(0xFF1F1B16).copy(alpha = 0.24f),
        checkHighlight = Color(0xFFB93835)
    )
    BoardPaletteId.WALNUT -> BoardColors(
        lightSquare = Color(0xFFE5D3B3),
        darkSquare = Color(0xFFA67B5B),
        lastMoveLight = Color(0xFFE8CA7E),
        lastMoveDark = Color(0xFFC59B4E),
        selectedSquare = Color(0xFFD99B26).copy(alpha = 0.38f),
        legalDot = Color(0xFF141415).copy(alpha = 0.28f),
        checkHighlight = Color(0xFFE06C68)
    )
    BoardPaletteId.PINE -> BoardColors(
        lightSquare = Color(0xFFECE7DB),
        darkSquare = Color(0xFF3F5E4B),
        lastMoveLight = Color(0xFFDFD1B5),
        lastMoveDark = Color(0xFF6B8568),
        selectedSquare = Color(0xFFDFD1B5).copy(alpha = 0.42f),
        legalDot = Color(0xFF34D399).copy(alpha = 0.72f),
        checkHighlight = Color(0xFFE06C68)
    )
    BoardPaletteId.ROSE -> BoardColors(
        lightSquare = Color(0xFFFAF0F1),
        darkSquare = Color(0xFFC96A76),
        lastMoveLight = Color(0xFFF3CED3),
        lastMoveDark = Color(0xFFD88892),
        selectedSquare = Color(0xFF8E2B38).copy(alpha = 0.30f),
        legalDot = Color(0xFF1F1B16).copy(alpha = 0.25f),
        checkHighlight = Color(0xFFB91C1C)
    )
    BoardPaletteId.CYAN -> BoardColors(
        lightSquare = Color(0xFFEAF7F8),
        darkSquare = Color(0xFF2B9AA8),
        lastMoveLight = Color(0xFFC5E8EC),
        lastMoveDark = Color(0xFF53B2BE),
        selectedSquare = Color(0xFF155E75).copy(alpha = 0.32f),
        legalDot = Color(0xFF0F172A).copy(alpha = 0.25f),
        checkHighlight = Color(0xFFDC2626)
    )
    BoardPaletteId.OCHRE -> BoardColors(
        lightSquare = Color(0xFFFDF8E6),
        darkSquare = Color(0xFFD4A12A),
        lastMoveLight = Color(0xFFF4E19F),
        lastMoveDark = Color(0xFFE0B852),
        selectedSquare = Color(0xFF854D0E).copy(alpha = 0.30f),
        legalDot = Color(0xFF1F1B16).copy(alpha = 0.26f),
        checkHighlight = Color(0xFFDC2626)
    )
    BoardPaletteId.GLACIER -> BoardColors(
        lightSquare = Color(0xFFDFE8F2),
        darkSquare = Color(0xFF5A7494),
        lastMoveLight = Color(0xFFBCD4EE),
        lastMoveDark = Color(0xFF6B9CE8),
        selectedSquare = Color(0xFF6B9CE8).copy(alpha = 0.38f),
        legalDot = Color(0xFF0E131B).copy(alpha = 0.28f),
        checkHighlight = Color(0xFFE06C68)
    )
    BoardPaletteId.SLATE -> BoardColors(
        lightSquare = Color(0xFFE2E6EC),
        darkSquare = Color(0xFF5D6B7E),
        lastMoveLight = Color(0xFFC8D3E1),
        lastMoveDark = Color(0xFF798AA0),
        selectedSquare = Color(0xFF334155).copy(alpha = 0.36f),
        legalDot = Color(0xFF0F172A).copy(alpha = 0.28f),
        checkHighlight = Color(0xFFDC2626)
    )
}

fun buildChessMePalette(prefs: AppPreferences): ChessMePalette {
    val boardColors = boardColorsFor(prefs.effectiveBoardPalette())
    return when (prefs.appTheme) {
        AppThemeId.PAPER_SAGE -> ChessMePalette(
            themeId = AppThemeId.PAPER_SAGE,
            isDark = false,
            pageBackground = Color(0xFFF5F1E8),
            cardSurface = Color(0xFFFCF9F3),
            raisedSurface = Color(0xFFE7DFD1),
            hairline = Color(0xFF1B1A17).copy(alpha = 0.10f),
            primaryText = Color(0xFF1B1A17),
            secondaryText = Color(0xFF3D3830),
            mutedText = Color(0xFF524B40),
            accent = Color(0xFF1F513B),
            onAccent = Color(0xFFF7F3EA),
            accentSoft = Color(0xFFE0ECE5),
            primaryButtonBg = Color(0xFF1F513B),
            primaryButtonFg = Color(0xFFF7F3EA),
            positive = Color(0xFF1F513B),
            negative = Color(0xFFA82C2A),
            board = boardColors
        )
        AppThemeId.WARM_SEPIA -> ChessMePalette(
            themeId = AppThemeId.WARM_SEPIA,
            isDark = false,
            pageBackground = Color(0xFFECE2CE),
            cardSurface = Color(0xFFF3EBDC),
            raisedSurface = Color(0xFFE2D6BE),
            hairline = Color(0xFF221B14).copy(alpha = 0.13f),
            primaryText = Color(0xFF221B14),
            secondaryText = Color(0xFF423629),
            mutedText = Color(0xFF574838),
            accent = Color(0xFF764319),
            onAccent = Color(0xFFF7F2E8),
            accentSoft = Color(0xFFE7D6C1),
            primaryButtonBg = Color(0xFF764319),
            primaryButtonFg = Color(0xFFF7F2E8),
            positive = Color(0xFF2A5B3F),
            negative = Color(0xFFA62E2B),
            board = boardColors
        )
        AppThemeId.OBSIDIAN_AMBER -> ChessMePalette(
            themeId = AppThemeId.OBSIDIAN_AMBER,
            isDark = true,
            pageBackground = Color(0xFF1A1B1E),
            cardSurface = Color(0xFF222428),
            raisedSurface = Color(0xFF2B2E34),
            hairline = Color(0xFFE6E3DC).copy(alpha = 0.12f),
            primaryText = Color(0xFFE6E3DC),
            secondaryText = Color(0xFFC4C2BA),
            mutedText = Color(0xFFA5A49E),
            accent = Color(0xFFE8AE42),
            onAccent = Color(0xFF1A1B1E),
            accentSoft = Color(0xFF332B1A),
            primaryButtonBg = Color(0xFFE6E3DC),
            primaryButtonFg = Color(0xFF1A1B1E),
            positive = Color(0xFF59D199),
            negative = Color(0xFFEA7A76),
            board = boardColors
        )
        AppThemeId.FOREST_CHAMPAGNE -> ChessMePalette(
            themeId = AppThemeId.FOREST_CHAMPAGNE,
            isDark = true,
            pageBackground = Color(0xFF161F1B),
            cardSurface = Color(0xFF1D2823),
            raisedSurface = Color(0xFF26342D),
            hairline = Color(0xFFE5E7E1).copy(alpha = 0.12f),
            primaryText = Color(0xFFE5E7E1),
            secondaryText = Color(0xFFC0CBC3),
            mutedText = Color(0xFFA1B1A6),
            accent = Color(0xFFE5D6B8),
            onAccent = Color(0xFF161F1B),
            accentSoft = Color(0xFF2B3B33),
            primaryButtonBg = Color(0xFFE5D6B8),
            primaryButtonFg = Color(0xFF161F1B),
            positive = Color(0xFF52DBA3),
            negative = Color(0xFFEA7A76),
            board = boardColors
        )
        AppThemeId.POP_DUOTONE -> {
            val accentColor = when (prefs.duotoneSwatch) {
                DuotoneSwatch.ROSE -> Color(0xFF9A3646)
                DuotoneSwatch.CYAN -> Color(0xFF15636E)
                DuotoneSwatch.OCHRE -> Color(0xFF7B5506)
                DuotoneSwatch.SLATE -> Color(0xFF334155)
            }
            ChessMePalette(
                themeId = AppThemeId.POP_DUOTONE,
                isDark = false,
                pageBackground = Color(0xFFF3F2EF),
                cardSurface = Color(0xFFF9F8F6),
                raisedSurface = Color(0xFFE9E7E2),
                hairline = Color(0xFF181818).copy(alpha = 0.12f),
                primaryText = Color(0xFF181818),
                secondaryText = Color(0xFF3A3A3A),
                mutedText = Color(0xFF525252),
                accent = accentColor,
                onAccent = Color(0xFFF9F8F6),
                accentSoft = accentColor.copy(alpha = 0.11f),
                primaryButtonBg = Color(0xFF181818),
                primaryButtonFg = Color(0xFFF9F8F6),
                positive = Color(0xFF157038),
                negative = Color(0xFFA81B1B),
                board = boardColors
            )
        }
        AppThemeId.MIDNIGHT_GLACIER -> ChessMePalette(
            themeId = AppThemeId.MIDNIGHT_GLACIER,
            isDark = true,
            pageBackground = Color(0xFF151B26),
            cardSurface = Color(0xFF1C2433),
            raisedSurface = Color(0xFF253044),
            hairline = Color(0xFFE6EAF2).copy(alpha = 0.12f),
            primaryText = Color(0xFFE6EAF2),
            secondaryText = Color(0xFFC2CBD9),
            mutedText = Color(0xFFA0ACC2),
            accent = Color(0xFF7EB0F5),
            onAccent = Color(0xFF151B26),
            accentSoft = Color(0xFF21324F),
            primaryButtonBg = Color(0xFFE6EAF2),
            primaryButtonFg = Color(0xFF151B26),
            positive = Color(0xFF59D199),
            negative = Color(0xFFF06C71),
            board = boardColors
        )
    }
}

val LocalChessMePalette = staticCompositionLocalOf { buildChessMePalette(AppPreferences()) }

object ChessMeTypography {
    val displayMobile = TextStyle(
        fontFamily = NewsreaderFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    )
    val headlineLarge = TextStyle(
        fontFamily = NewsreaderFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.2).sp
    )
    val headlineMedium = TextStyle(
        fontFamily = NewsreaderFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.1).sp
    )
    val sectionTitle = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 22.sp
    )
    val titleMedium = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp
    )
    val bodyMedium = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    )
    val bodySmall = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontFeatureSettings = "tnum"
    )
    val labelMedium = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontFeatureSettings = "tnum"
    )
    val monoMedium = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontFeatureSettings = "tnum, zero"
    )
    val monoSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum, zero"
    )
    val clockLarge = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        fontFeatureSettings = "tnum, zero"
    )
}

object ChessMeRadii {
    val keycap = RoundedCornerShape(4.dp)
    val tag = RoundedCornerShape(8.dp)
    val control = RoundedCornerShape(8.dp)
    val cta = RoundedCornerShape(8.dp)
    val card = RoundedCornerShape(12.dp)
}

object ChessMeSpacing {
    val page = 16.dp
    val section = 24.dp
    val gap = 8.dp
}

@Composable
fun ChessMeTheme(
    preferences: AppPreferences = AppPreferences(),
    content: @Composable () -> Unit
) {
    val palette = buildChessMePalette(preferences)
    val m3Scheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.pageBackground,
            onBackground = palette.primaryText,
            surface = palette.cardSurface,
            onSurface = palette.primaryText,
            surfaceVariant = palette.raisedSurface,
            onSurfaceVariant = palette.secondaryText,
            outline = palette.hairline,
            error = palette.negative
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.pageBackground,
            onBackground = palette.primaryText,
            surface = palette.cardSurface,
            onSurface = palette.primaryText,
            surfaceVariant = palette.raisedSurface,
            onSurfaceVariant = palette.secondaryText,
            outline = palette.hairline,
            error = palette.negative
        )
    }

    val m3Typography = Typography(
        displaySmall = ChessMeTypography.displayMobile,
        headlineMedium = ChessMeTypography.headlineLarge,
        headlineSmall = ChessMeTypography.headlineMedium,
        titleLarge = ChessMeTypography.sectionTitle,
        titleMedium = ChessMeTypography.titleMedium,
        bodyLarge = ChessMeTypography.bodyMedium,
        bodyMedium = ChessMeTypography.bodyMedium,
        bodySmall = ChessMeTypography.bodySmall,
        labelLarge = ChessMeTypography.labelMedium,
        labelMedium = ChessMeTypography.labelMedium,
        labelSmall = ChessMeTypography.monoSmall
    )

    CompositionLocalProvider(LocalChessMePalette provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = m3Typography,
            shapes = Shapes(
                extraSmall = ChessMeRadii.keycap,
                small = ChessMeRadii.control,
                medium = ChessMeRadii.cta,
                large = ChessMeRadii.card
            ),
            content = content
        )
    }
}
