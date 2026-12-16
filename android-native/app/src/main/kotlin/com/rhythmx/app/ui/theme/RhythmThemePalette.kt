package com.rhythmx.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.rhythmx.app.model.AppAppearanceMode
import com.rhythmx.app.model.AppThemePalette

@Immutable
data class BentoColorSpec(
  val startBg: Color,
  val endBg: Color,
  val border: Color,
  val iconTint: Color,
)

/**
 * Unified, immutable token palette powering every RhythmX surface across:
 * - Default Crimson Dark (100% bit-for-bit identical to the signature RhythmX red dark aesthetic)
 * - Full White / Light Mode (auto-enabled when Android Dark Mode is OFF, or manually in Settings)
 * - Luxury Dark & Light variants for Sapphire Blue, Emerald, Amethyst, Champagne Gold, Cyan, Rose Couture, and Nothing Minimal.
 */
@Immutable
data class RhythmPalette(
  val appearanceMode: AppAppearanceMode,
  val themePalette: AppThemePalette,
  val isDark: Boolean,
  val isAmoled: Boolean,
  val isNothing: Boolean,
  val isDefaultCrimsonDark: Boolean,
  val glassEnabled: Boolean,
  val glassBlurDp: Float,
  val glassOpacity: Float,
  val accent: Color,
  val accentStrong: Color,
  val accentSoft: Color,
  val onAccent: Color,
  val backdropBase: Color,
  val backdropRadialTop: Color,
  val backdropRadialMid: Color,
  val backdropRadialBottom: Color,
  val backdropTopGlow: Color,
  val backdropBottomGlow: Color,
  val surface: Color,
  val surfaceElevated: Color,
  val cardContainer: Color,
  val cardContainerAlt: Color,
  val rowSurface: Color,
  val rowActiveSurface: Color,
  val rowBorder: Color,
  val rowActiveBorder: Color,
  val wellSurface: Color,
  val dialogSurface: Color,
  val modalSurface: Color,
  val searchFieldBg: Color,
  val chipContainer: Color,
  val chipBorder: Color,
  val glassBackground: Color,
  val glassTint: Color,
  val dockPillTint: Color,
  val slideTabsTint: Color,
  val islandTint: Color,
  val glassFallbackTop: Color,
  val glassFallbackBottom: Color,
  val glassSheenTop: Color,
  val glassSheenBottom: Color,
  val glassRimTop: Color,
  val glassRimMid: Color,
  val glassRimBottom: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textMuted: Color,
  val activeTitle: Color,
  val heart: Color,
  val offlineBannerBg: Color,
  val softBadgeBg: Color,
  val softBadgeBorder: Color,
  val softBadgeText: Color,
  val savedBadgeBg: Color,
  val savedBadgeText: Color,
  val toastBg: Color,
  val toastBorder: Color,
  val playPillBg: Color,
  val playPillIcon: Color,
  val inactiveButtonFill: Color,
  val artworkPlaceholderStops: List<Color>,
  val artworkPlaceholderSolid: Color,
  val loadingRadialStops: List<Color>,
  val loadingPrimaryText: Color,
  val loadingBarTrack: Color,
  val bentoPalettes: List<BentoColorSpec>,
  val glowMeshBase: Color,
  val glowMeshVeilMid: Color,
  val glowMeshVeilBottom: Color,
)

private data class DarkPaletteSpec(
  val backdropBase: Color,
  val radialTop: Color,
  val radialMid: Color,
  val radialBottom: Color,
  val accentStrong: Color,
  val accent: Color,
  val accentSoft: Color,
  val surface: Color,
  val surfaceElevated: Color,
  val cardContainer: Color,
  val dialogSurface: Color,
  val wellSurface: Color,
  val glassRgb: Color,
  val activeTitle: Color,
  val heart: Color,
  val loadingStops: List<Color>,
  val artworkStops: List<Color>,
  val artworkSolid: Color,
  val bento: List<BentoColorSpec>,
)

private fun darkSpecFor(palette: AppThemePalette): DarkPaletteSpec = when (palette) {
  // Exact 100% preserved signature RhythmX Crimson Red dark values!
  AppThemePalette.CRIMSON -> DarkPaletteSpec(
    backdropBase = RhythmCrimsonBase,
    radialTop = RhythmCrimsonRadialTop,
    radialMid = RhythmCrimsonRadialMid,
    radialBottom = RhythmCrimsonDark,
    accentStrong = RhythmRed,
    accent = RhythmRose,
    accentSoft = Color(0xFFFDA4AF),
    surface = RhythmSurface,
    surfaceElevated = RhythmSurfaceElevated,
    cardContainer = Color(0xD91A0B12),
    dialogSurface = Color(0xFF1A0B12),
    wellSurface = Color(0xFF0E0509),
    glassRgb = Color(0xFF160208),
    activeTitle = RhythmCoralTitle,
    heart = RhythmHeart,
    loadingStops = listOf(Color(0xFF5C0618), Color(0xFF1E0107), Color(0xFF060002)),
    artworkStops = listOf(Color(0xFF3A0718), Color(0xFF1C040D), Color(0xFF0A0206)),
    artworkSolid = Color(0xFF22050B),
    bento = listOf(
      BentoColorSpec(Color(0x55E11D48), Color(0x664C0519), RhythmRose.copy(alpha = 0.22f), RhythmHeart),
      BentoColorSpec(Color(0x45DC2626), Color(0x40180207), RhythmRose.copy(alpha = 0.22f), Color(0xFFFCA5A5)),
      BentoColorSpec(Color(0x3DF59E0B), Color(0x45180207), RhythmRose.copy(alpha = 0.22f), Color(0xFFFCD34D)),
      BentoColorSpec(Color(0x38F43F5E), Color(0x45180207), RhythmRose.copy(alpha = 0.22f), Color(0xFFFECDD3)),
    ),
  )

  AppThemePalette.SAPPHIRE -> DarkPaletteSpec(
    backdropBase = Color(0xFF020B29),
    radialTop = Color(0xFF0B3F9E),
    radialMid = Color(0xFF031942),
    radialBottom = Color(0xFF00040A),
    accentStrong = Color(0xFF2563EB),
    accent = Color(0xFF3B82F6),
    accentSoft = Color(0xFF93C5FD),
    surface = Color(0xFF050F24),
    surfaceElevated = Color(0xFF0B1936),
    cardContainer = Color(0xD90A1329),
    dialogSurface = Color(0xFF0A142B),
    wellSurface = Color(0xFF040917),
    glassRgb = Color(0xFF040D22),
    activeTitle = Color(0xFF60A5FA),
    heart = Color(0xFF60A5FA),
    loadingStops = listOf(Color(0xFF072B6B), Color(0xFF03102B), Color(0xFF00040A)),
    artworkStops = listOf(Color(0xFF0A2454), Color(0xFF061433), Color(0xFF020714)),
    artworkSolid = Color(0xFF091A3B),
    bento = listOf(
      BentoColorSpec(Color(0x552563EB), Color(0x66061A4D), Color(0xFF3B82F6).copy(alpha = 0.24f), Color(0xFF60A5FA)),
      BentoColorSpec(Color(0x450284C7), Color(0x40051126), Color(0xFF38BDF8).copy(alpha = 0.24f), Color(0xFF7DD3FC)),
      BentoColorSpec(Color(0x3D6366F1), Color(0x45051126), Color(0xFF818CF8).copy(alpha = 0.24f), Color(0xFFA5B4FC)),
      BentoColorSpec(Color(0x383B82F6), Color(0x45051126), Color(0xFF60A5FA).copy(alpha = 0.24f), Color(0xFFBFDBFE)),
    ),
  )

  AppThemePalette.EMERALD -> DarkPaletteSpec(
    backdropBase = Color(0xFF002916),
    radialTop = Color(0xFF098A4E),
    radialMid = Color(0xFF023D22),
    radialBottom = Color(0xFF000A05),
    accentStrong = Color(0xFF059669),
    accent = Color(0xFF10B981),
    accentSoft = Color(0xFF6EE7B7),
    surface = Color(0xFF041C11),
    surfaceElevated = Color(0xFF08291A),
    cardContainer = Color(0xD9072115),
    dialogSurface = Color(0xFF092418),
    wellSurface = Color(0xFF03120B),
    glassRgb = Color(0xFF03180F),
    activeTitle = Color(0xFF34D399),
    heart = Color(0xFF34D399),
    loadingStops = listOf(Color(0xFF075E38), Color(0xFF022114), Color(0xFF000904)),
    artworkStops = listOf(Color(0xFF094228), Color(0xFF052115), Color(0xFF020D08)),
    artworkSolid = Color(0xFF082618),
    bento = listOf(
      BentoColorSpec(Color(0x55059669), Color(0x66033622), Color(0xFF10B981).copy(alpha = 0.24f), Color(0xFF34D399)),
      BentoColorSpec(Color(0x450D9488), Color(0x40031C15), Color(0xFF2DD4BF).copy(alpha = 0.24f), Color(0xFF5EEAD4)),
      BentoColorSpec(Color(0x3D65A30D), Color(0x45041C11), Color(0xFF84CC16).copy(alpha = 0.24f), Color(0xFFBEF264)),
      BentoColorSpec(Color(0x3810B981), Color(0x45041C11), Color(0xFF34D399).copy(alpha = 0.24f), Color(0xFFA7F3D0)),
    ),
  )

  AppThemePalette.AMETHYST -> DarkPaletteSpec(
    backdropBase = Color(0xFF1A0329),
    radialTop = Color(0xFF6D28D9),
    radialMid = Color(0xFF2F084A),
    radialBottom = Color(0xFF07010D),
    accentStrong = Color(0xFF7C3AED),
    accent = Color(0xFF8B5CF6),
    accentSoft = Color(0xFFC4B5FD),
    surface = Color(0xFF120621),
    surfaceElevated = Color(0xFF1C0B33),
    cardContainer = Color(0xD9160A29),
    dialogSurface = Color(0xFF190C2E),
    wellSurface = Color(0xFF0B0414),
    glassRgb = Color(0xFF110421),
    activeTitle = Color(0xFFA78BFA),
    heart = Color(0xFFA78BFA),
    loadingStops = listOf(Color(0xFF4C1D95), Color(0xFF1B0738), Color(0xFF07010D)),
    artworkStops = listOf(Color(0xFF321061), Color(0xFF180733), Color(0xFF080212)),
    artworkSolid = Color(0xFF1D0C38),
    bento = listOf(
      BentoColorSpec(Color(0x557C3AED), Color(0x662B0B5E), Color(0xFF8B5CF6).copy(alpha = 0.24f), Color(0xFFA78BFA)),
      BentoColorSpec(Color(0x459333EA), Color(0x4016062E), Color(0xFFC084FC).copy(alpha = 0.24f), Color(0xFFD8B4FE)),
      BentoColorSpec(Color(0x3D6366F1), Color(0x4516062E), Color(0xFF818CF8).copy(alpha = 0.24f), Color(0xFFA5B4FC)),
      BentoColorSpec(Color(0x38A855F7), Color(0x4516062E), Color(0xFFC084FC).copy(alpha = 0.24f), Color(0xFFE9D5FF)),
    ),
  )

  AppThemePalette.AMBER_GOLD -> DarkPaletteSpec(
    backdropBase = Color(0xFF241500),
    radialTop = Color(0xFFB46909),
    radialMid = Color(0xFF3D2302),
    radialBottom = Color(0xFF0A0600),
    accentStrong = Color(0xFFD97706),
    accent = Color(0xFFF59E0B),
    accentSoft = Color(0xFFFDE68A),
    surface = Color(0xFF1A1104),
    surfaceElevated = Color(0xFF261907),
    cardContainer = Color(0xD91F1507),
    dialogSurface = Color(0xFF211608),
    wellSurface = Color(0xFF100B03),
    glassRgb = Color(0xFF181002),
    activeTitle = Color(0xFFFBBF24),
    heart = Color(0xFFFBBF24),
    loadingStops = listOf(Color(0xFF784304), Color(0xFF261401), Color(0xFF0A0600)),
    artworkStops = listOf(Color(0xFF472905), Color(0xFF211303), Color(0xFF0D0701)),
    artworkSolid = Color(0xFF291A06),
    bento = listOf(
      BentoColorSpec(Color(0x55D97706), Color(0x664D2903), Color(0xFFF59E0B).copy(alpha = 0.24f), Color(0xFFFBBF24)),
      BentoColorSpec(Color(0x45EA580C), Color(0x40241203), Color(0xFFFB923C).copy(alpha = 0.24f), Color(0xFFFDBA74)),
      BentoColorSpec(Color(0x3DEAB308), Color(0x45241603), Color(0xFFFACC15).copy(alpha = 0.24f), Color(0xFFFEF08A)),
      BentoColorSpec(Color(0x38F59E0B), Color(0x45241403), Color(0xFFFCD34D).copy(alpha = 0.24f), Color(0xFFFDE68A)),
    ),
  )

  AppThemePalette.OBSIDIAN_CYAN -> DarkPaletteSpec(
    backdropBase = Color(0xFF001F29),
    radialTop = Color(0xFF0891B2),
    radialMid = Color(0xFF023142),
    radialBottom = Color(0xFF00080C),
    accentStrong = Color(0xFF0891B2),
    accent = Color(0xFF06B6D4),
    accentSoft = Color(0xFF67E8F9),
    surface = Color(0xFF041720),
    surfaceElevated = Color(0xFF082430),
    cardContainer = Color(0xD9071D26),
    dialogSurface = Color(0xFF09222C),
    wellSurface = Color(0xFF030F14),
    glassRgb = Color(0xFF03141C),
    activeTitle = Color(0xFF22D3EE),
    heart = Color(0xFF22D3EE),
    loadingStops = listOf(Color(0xFF07596E), Color(0xFF02202B), Color(0xFF00080C)),
    artworkStops = listOf(Color(0xFF093E4F), Color(0xFF042029), Color(0xFF020D12)),
    artworkSolid = Color(0xFF082630),
    bento = listOf(
      BentoColorSpec(Color(0x550891B2), Color(0x66033645), Color(0xFF06B6D4).copy(alpha = 0.24f), Color(0xFF22D3EE)),
      BentoColorSpec(Color(0x450284C7), Color(0x40031C2E), Color(0xFF38BDF8).copy(alpha = 0.24f), Color(0xFF7DD3FC)),
      BentoColorSpec(Color(0x3D14B8A6), Color(0x4503211E), Color(0xFF2DD4BF).copy(alpha = 0.24f), Color(0xFF5EEAD4)),
      BentoColorSpec(Color(0x3806B6D4), Color(0x45041D26), Color(0xFF67E8F9).copy(alpha = 0.24f), Color(0xFFA5F3FC)),
    ),
  )

  AppThemePalette.ROSE_QUARTZ -> DarkPaletteSpec(
    backdropBase = Color(0xFF29051A),
    radialTop = Color(0xFFBE185D),
    radialMid = Color(0xFF420628),
    radialBottom = Color(0xFF0B0207),
    accentStrong = Color(0xFFDB2777),
    accent = Color(0xFFEC4899),
    accentSoft = Color(0xFFF9A8D4),
    surface = Color(0xFF1A0513),
    surfaceElevated = Color(0xFF26091C),
    cardContainer = Color(0xD91F0918),
    dialogSurface = Color(0xFF220A1A),
    wellSurface = Color(0xFF10040C),
    glassRgb = Color(0xFF180310),
    activeTitle = Color(0xFFF472B6),
    heart = Color(0xFFF472B6),
    loadingStops = listOf(Color(0xFF7A0D3D), Color(0xFF260314), Color(0xFF0B0207)),
    artworkStops = listOf(Color(0xFF470829), Color(0xFF220414), Color(0xFF0D0208)),
    artworkSolid = Color(0xFF29081B),
    bento = listOf(
      BentoColorSpec(Color(0x55DB2777), Color(0x664D0528), Color(0xFFEC4899).copy(alpha = 0.24f), Color(0xFFF472B6)),
      BentoColorSpec(Color(0x45C026D3), Color(0x40260429), Color(0xFFE879F9).copy(alpha = 0.24f), Color(0xFFF0ABFC)),
      BentoColorSpec(Color(0x3DF43F5E), Color(0x45290617), Color(0xFFFB7185).copy(alpha = 0.24f), Color(0xFFFDA4AF)),
      BentoColorSpec(Color(0x38EC4899), Color(0x4526081B), Color(0xFFF9A8D4).copy(alpha = 0.24f), Color(0xFFFBCFE8)),
    ),
  )

  AppThemePalette.NOTHING_MONO -> DarkPaletteSpec(
    backdropBase = Color(0xFF000000),
    radialTop = Color(0xFF1B1B1E),
    radialMid = Color(0xFF0B0B0D),
    radialBottom = Color(0xFF000000),
    accentStrong = Color(0xFFD71921),
    accent = Color(0xFFD71921),
    accentSoft = Color(0xFFE4E4E7),
    surface = Color(0xFF111111),
    surfaceElevated = Color(0xFF1C1C1E),
    cardContainer = Color(0xF0111111),
    dialogSurface = Color(0xFF161618),
    wellSurface = Color(0xFF09090A),
    glassRgb = Color(0xFF111111),
    activeTitle = Color(0xFFFFFFFF),
    heart = Color(0xFFD71921),
    loadingStops = listOf(Color(0xFF27272A), Color(0xFF09090B), Color(0xFF000000)),
    artworkStops = listOf(Color(0xFF27272A), Color(0xFF18181B), Color(0xFF09090B)),
    artworkSolid = Color(0xFF1C1C1E),
    bento = listOf(
      BentoColorSpec(Color(0xFF18181B), Color(0xFF0C0C0E), Color(0xFF2A2A2D), Color(0xFFD71921)),
      BentoColorSpec(Color(0xFF18181B), Color(0xFF0C0C0E), Color(0xFF2A2A2D), Color(0xFFFFFFFF)),
      BentoColorSpec(Color(0xFF18181B), Color(0xFF0C0C0E), Color(0xFF2A2A2D), Color(0xFFD4D4D8)),
      BentoColorSpec(Color(0xFF18181B), Color(0xFF0C0C0E), Color(0xFF2A2A2D), Color(0xFFF4F4F5)),
    ),
  )
}

private data class LightPaletteSpec(
  val accentStrong: Color,
  val accent: Color,
  val accentDeepText: Color,
  val softTint: Color,
  val radialTop: Color,
  val radialMid: Color,
)

private fun lightSpecFor(palette: AppThemePalette): LightPaletteSpec = when (palette) {
  AppThemePalette.CRIMSON -> LightPaletteSpec(
    accentStrong = Color(0xFFDC2626),
    accent = Color(0xFFE11D48),
    accentDeepText = Color(0xFFBE123C),
    softTint = Color(0xFFFFF1F3),
    radialTop = Color(0xFFFFDCE2),
    radialMid = Color(0xFFFFF6F8),
  )
  AppThemePalette.SAPPHIRE -> LightPaletteSpec(
    accentStrong = Color(0xFF1D4ED8),
    accent = Color(0xFF2563EB),
    accentDeepText = Color(0xFF1E40AF),
    softTint = Color(0xFFEFF6FF),
    radialTop = Color(0xFFDBEAFE),
    radialMid = Color(0xFFF5F9FF),
  )
  AppThemePalette.EMERALD -> LightPaletteSpec(
    accentStrong = Color(0xFF047857),
    accent = Color(0xFF059669),
    accentDeepText = Color(0xFF065F46),
    softTint = Color(0xFFECFDF5),
    radialTop = Color(0xFFD1FAE5),
    radialMid = Color(0xFFF4FBF8),
  )
  AppThemePalette.AMETHYST -> LightPaletteSpec(
    accentStrong = Color(0xFF6D28D9),
    accent = Color(0xFF7C3AED),
    accentDeepText = Color(0xFF5B21B6),
    softTint = Color(0xFFF5F3FF),
    radialTop = Color(0xFFEDE9FE),
    radialMid = Color(0xFFF9F7FF),
  )
  AppThemePalette.AMBER_GOLD -> LightPaletteSpec(
    accentStrong = Color(0xFFB45309),
    accent = Color(0xFFD97706),
    accentDeepText = Color(0xFF92400E),
    softTint = Color(0xFFFFFBEB),
    radialTop = Color(0xFFFEF3C7),
    radialMid = Color(0xFFFFFCF3),
  )
  AppThemePalette.OBSIDIAN_CYAN -> LightPaletteSpec(
    accentStrong = Color(0xFF0E7490),
    accent = Color(0xFF0891B2),
    accentDeepText = Color(0xFF155E75),
    softTint = Color(0xFFECFEFF),
    radialTop = Color(0xFFCFFAFE),
    radialMid = Color(0xFFF3FEFF),
  )
  AppThemePalette.ROSE_QUARTZ -> LightPaletteSpec(
    accentStrong = Color(0xFFBE185D),
    accent = Color(0xFFDB2777),
    accentDeepText = Color(0xFF9D174D),
    softTint = Color(0xFFFDF2F8),
    radialTop = Color(0xFFFCE7F3),
    radialMid = Color(0xFFFEF7FB),
  )
  AppThemePalette.NOTHING_MONO -> LightPaletteSpec(
    accentStrong = Color(0xFFD71921),
    accent = Color(0xFFD71921),
    accentDeepText = Color(0xFFB91C1C),
    softTint = Color(0xFFF4F4F5),
    radialTop = Color(0xFFE4E4E7),
    radialMid = Color(0xFFF6F6F7),
  )
}

fun contrastInkOn(color: Color): Color {
  val lum = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
  return if (lum > 0.56f) Color(0xFF0F172A) else Color.White
}

fun resolveRhythmPalette(
  isDark: Boolean,
  appearanceMode: AppAppearanceMode,
  themePalette: AppThemePalette,
  glassEnabled: Boolean = true,
  glassBlurDp: Float = 20f,
  glassOpacity: Float = 0.86f,
): RhythmPalette {
  val isAmoled = isDark && appearanceMode == AppAppearanceMode.AMOLED
  val isNothing = themePalette == AppThemePalette.NOTHING_MONO
  val isDefaultCrimsonDark = isDark && !isAmoled && themePalette == AppThemePalette.CRIMSON

  if (isDark) {
    val spec = darkSpecFor(themePalette)
    val amoledBase = if (isAmoled) Color.Black else spec.backdropBase
    val amoledMid = if (isAmoled) Color(0xFF050507) else spec.radialMid
    val amoledBottom = if (isAmoled) Color.Black else spec.radialBottom
    val cardBg = if (isAmoled) Color(0xF00E0E12) else spec.cardContainer
    val rowBg = if (isDefaultCrimsonDark) {
      Color.White.copy(alpha = 0.08f)
    } else if (isAmoled) {
      Color.White.copy(alpha = 0.06f)
    } else {
      Color.White.copy(alpha = 0.08f)
    }
    return RhythmPalette(
      appearanceMode = appearanceMode,
      themePalette = themePalette,
      isDark = true,
      isAmoled = isAmoled,
      isNothing = isNothing,
      isDefaultCrimsonDark = isDefaultCrimsonDark,
      glassEnabled = glassEnabled,
      glassBlurDp = glassBlurDp,
      glassOpacity = glassOpacity,
      accent = spec.accent,
      accentStrong = spec.accentStrong,
      accentSoft = spec.accentSoft,
      onAccent = if (isDefaultCrimsonDark) Color.White else contrastInkOn(spec.accent),
      backdropBase = amoledBase,
      backdropRadialTop = if (isAmoled) spec.accentStrong.copy(alpha = 0.22f) else spec.radialTop,
      backdropRadialMid = amoledMid,
      backdropRadialBottom = amoledBottom,
      backdropTopGlow = spec.accentStrong.copy(alpha = if (isAmoled) 0.14f else 0.24f),
      backdropBottomGlow = spec.accentStrong.copy(alpha = if (isAmoled) 0.12f else 0.22f),
      surface = if (isAmoled) Color(0xFF08080A) else spec.surface,
      surfaceElevated = if (isAmoled) Color(0xFF141418) else spec.surfaceElevated,
      cardContainer = cardBg,
      cardContainerAlt = if (isAmoled) Color(0xE0121216) else spec.cardContainer,
      rowSurface = rowBg,
      rowActiveSurface = Color.White.copy(alpha = 0.15f),
      rowBorder = Color.White.copy(alpha = 0.10f),
      rowActiveBorder = spec.accent.copy(alpha = 0.55f),
      wellSurface = if (isAmoled) Color(0xFF050507) else spec.wellSurface,
      dialogSurface = if (isAmoled) Color(0xFF111114) else spec.dialogSurface,
      modalSurface = if (isAmoled) Color(0xFF0D0D10) else spec.surface,
      searchFieldBg = if (isAmoled) Color(0xCC111114) else spec.glassRgb.copy(alpha = 0.72f),
      chipContainer = Color.White.copy(alpha = 0.08f),
      chipBorder = Color.White.copy(alpha = 0.14f),
      glassBackground = if (isAmoled) Color.Black else spec.glassRgb,
      glassTint = spec.glassRgb.copy(alpha = 0.34f),
      dockPillTint = spec.glassRgb.copy(alpha = 0.24f),
      slideTabsTint = spec.glassRgb.copy(alpha = 0.22f),
      islandTint = spec.glassRgb.copy(alpha = 0.21f),
      glassFallbackTop = Color.White.copy(alpha = 0.16f),
      glassFallbackBottom = spec.glassRgb.copy(alpha = 0.60f),
      glassSheenTop = Color.White.copy(alpha = 0.14f),
      glassSheenBottom = Color.White.copy(alpha = 0.05f),
      glassRimTop = Color.White,
      glassRimMid = Color.White.copy(alpha = 0.08f),
      glassRimBottom = Color.White,
      textPrimary = Color.White,
      textSecondary = Color.White.copy(alpha = 0.68f),
      textMuted = Color.White.copy(alpha = 0.45f),
      activeTitle = spec.activeTitle,
      heart = spec.heart,
      offlineBannerBg = if (isDefaultCrimsonDark) Color(0xFF7F1D1D) else spec.accentStrong.copy(alpha = 0.85f),
      softBadgeBg = spec.accent.copy(alpha = 0.16f),
      softBadgeBorder = spec.accent.copy(alpha = 0.35f),
      softBadgeText = spec.accentSoft,
      savedBadgeBg = Color(0xFF064E3B).copy(alpha = 0.65f),
      savedBadgeText = Color(0xFFA7F3D0),
      toastBg = spec.surface.copy(alpha = 0.95f),
      toastBorder = spec.accent.copy(alpha = 0.55f),
      playPillBg = Color.White,
      playPillIcon = RhythmDarkInk,
      inactiveButtonFill = Color.White.copy(alpha = 0.10f),
      artworkPlaceholderStops = spec.artworkStops,
      artworkPlaceholderSolid = spec.artworkSolid,
      loadingRadialStops = spec.loadingStops,
      loadingPrimaryText = Color.White,
      loadingBarTrack = Color.White.copy(alpha = 0.14f),
      bentoPalettes = spec.bento,
      glowMeshBase = Color(0xFF090508),
      glowMeshVeilMid = Color(0x33080406),
      glowMeshVeilBottom = Color(0xBB080406),
    )
  }

  // Full Crisp White / Daylight Mode (automatically activated when Dark Mode is OFF on device or chosen in Settings)
  val light = lightSpecFor(themePalette)
  val purePaper = if (isNothing) Color(0xFFF4F4F5) else Color(0xFFFFFFFF)
  val crispCard = Color(0xFFFFFFFF)
  val cardBorder = if (isNothing) Color(0xFFD4D4D8) else Color(0x180F172A)
  return RhythmPalette(
    appearanceMode = appearanceMode,
    themePalette = themePalette,
    isDark = false,
    isAmoled = false,
    isNothing = isNothing,
    isDefaultCrimsonDark = false,
    glassEnabled = glassEnabled,
    glassBlurDp = glassBlurDp,
    glassOpacity = glassOpacity,
    accent = light.accent,
    accentStrong = light.accentStrong,
    accentSoft = light.accentDeepText,
    onAccent = Color.White,
    backdropBase = purePaper,
    backdropRadialTop = light.radialTop,
    backdropRadialMid = light.radialMid,
    backdropRadialBottom = purePaper,
    backdropTopGlow = light.accent.copy(alpha = 0.12f),
    backdropBottomGlow = light.accentStrong.copy(alpha = 0.08f),
    surface = crispCard,
    surfaceElevated = light.softTint,
    cardContainer = Color(0xFAFFFFFF),
    cardContainerAlt = light.softTint.copy(alpha = 0.78f),
    rowSurface = Color(0xF5FFFFFF),
    rowActiveSurface = light.softTint,
    rowBorder = cardBorder,
    rowActiveBorder = light.accent.copy(alpha = 0.55f),
    wellSurface = Color(0xFFF1F5F9),
    dialogSurface = crispCard,
    modalSurface = Color(0xFFFAFAFC),
    searchFieldBg = Color(0xFFFFFFFF),
    chipContainer = Color(0xFFFFFFFF),
    chipBorder = Color(0x200F172A),
    glassBackground = Color(0xFFFFFFFF),
    glassTint = Color(0xD8FFFFFF),
    dockPillTint = Color(0xE8FFFFFF),
    slideTabsTint = Color(0xEBFFFFFF),
    islandTint = Color(0xECFFFFFF),
    glassFallbackTop = Color(0xFCFFFFFF),
    glassFallbackBottom = light.softTint.copy(alpha = 0.94f),
    glassSheenTop = Color.White.copy(alpha = 0.65f),
    glassSheenBottom = light.accent.copy(alpha = 0.04f),
    glassRimTop = Color(0xFF0F172A).copy(alpha = 0.12f),
    glassRimMid = Color(0xFF0F172A).copy(alpha = 0.05f),
    glassRimBottom = Color(0xFF0F172A).copy(alpha = 0.14f),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF94A3B8),
    activeTitle = light.accentDeepText,
    heart = light.accent,
    offlineBannerBg = Color(0xFFDC2626),
    softBadgeBg = light.accent.copy(alpha = 0.11f),
    softBadgeBorder = light.accent.copy(alpha = 0.30f),
    softBadgeText = light.accentDeepText,
    savedBadgeBg = Color(0xFFDCFCE7),
    savedBadgeText = Color(0xFF166534),
    toastBg = Color(0xFAFFFFFF),
    toastBorder = light.accent.copy(alpha = 0.45f),
    playPillBg = light.accent,
    playPillIcon = Color.White,
    inactiveButtonFill = Color(0x0D0F172A),
    artworkPlaceholderStops = listOf(light.radialTop, light.softTint, Color(0xFFE2E8F0)),
    artworkPlaceholderSolid = light.softTint,
    loadingRadialStops = listOf(light.radialTop, Color(0xFFFAFAFC), Color(0xFFFFFFFF)),
    loadingPrimaryText = Color(0xFF0F172A),
    loadingBarTrack = Color(0x180F172A),
    bentoPalettes = listOf(
      BentoColorSpec(light.radialTop.copy(alpha = 0.85f), Color.White, light.accent.copy(alpha = 0.25f), light.accent),
      BentoColorSpec(Color(0xFFDBEAFE), Color.White, Color(0xFF3B82F6).copy(alpha = 0.24f), Color(0xFF1D4ED8)),
      BentoColorSpec(Color(0xFFFEF3C7), Color.White, Color(0xFFF59E0B).copy(alpha = 0.25f), Color(0xFFB45309)),
      BentoColorSpec(Color(0xFFDCFCE7), Color.White, Color(0xFF10B981).copy(alpha = 0.24f), Color(0xFF047857)),
    ),
    glowMeshBase = Color(0xFFF8FAFC),
    glowMeshVeilMid = Color(0x22FFFFFF),
    glowMeshVeilBottom = Color(0x99F8FAFC),
  )
}

val LocalRhythmPalette = staticCompositionLocalOf {
  resolveRhythmPalette(
    isDark = true,
    appearanceMode = AppAppearanceMode.SYSTEM,
    themePalette = AppThemePalette.CRIMSON,
  )
}

val LocalGlassEnabled = compositionLocalOf { true }
val LocalGlassBlurDp = compositionLocalOf { 20f }

val RhythmTheme: RhythmPalette
  @Composable
  @ReadOnlyComposable
  get() = LocalRhythmPalette.current
