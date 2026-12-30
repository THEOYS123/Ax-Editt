package com.ax.edit.ui.theme

import androidx.compose.ui.graphics.Color
import com.ax.edit.data.SyntaxTheme

// Ax-Edit Dark Theme (DEFAULT) — strictly monochrome app shell
val AxDarkBackground = Color(0xFF090909)
val AxPureBlack = Color(0xFF000000)
val AxDarkSurfacePrimary = Color(0xFF141414)
val AxDarkSurfaceSecondary = Color(0xFF1D1D1D)
val AxDarkBorder = Color(0xFF303030)
val AxDarkTextPrimary = Color(0xFFFFFFFF)
val AxDarkTextSecondary = Color(0xFFA6A6A6)
val AxDarkDisabled = Color(0xFF666666)
val AxDarkCurrentLine = Color(0xFF171717)
val AxDarkSearchHighlight = Color(0xFF3A3A3A)

// Ax-Edit Light Theme — strictly monochrome app shell
val AxLightBackground = Color(0xFFFFFFFF)
val AxLightSurfacePrimary = Color(0xFFF5F5F5)
val AxLightSurfaceSecondary = Color(0xFFEBEBEB)
val AxLightBorder = Color(0xFFDADADA)
val AxLightTextPrimary = Color(0xFF111111)
val AxLightTextSecondary = Color(0xFF666666)
val AxLightDisabled = Color(0xFFA0A0A0)
val AxLightCurrentLine = Color(0xFFF0F0F0)
val AxLightSearchHighlight = Color(0xFFD4D4D4)

/**
 * Rich token color palette for the single-pass stateful syntax highlighter.
 * Supports Vibrant (default), Soft, and Monochrome palettes on both dark & light themes.
 */
data class AxSyntaxColors(
    val plain: Color,
    val keyword: Color,
    val controlKeyword: Color,
    val typeName: Color,
    val function: Color,
    val variable: Color,
    val string: Color,
    val escape: Color,
    val number: Color,
    val comment: Color,
    val operator: Color,
    val punctuation: Color,
    val property: Color,
    val tag: Color,
    val attribute: Color,
    val selector: Color,
    val constant: Color,
    val builtIn: Color,
    val annotation: Color,
    val gutterText: Color,
    val currentLineBg: Color,
    val bracketMatchBg: Color,
    val searchMatchBg: Color,
    val invisibleChar: Color,
)

// Monochrome tonal palettes (for AX_MONOCHROME mode)
val DarkSyntaxColors = AxSyntaxColors(
    plain = Color(0xFFE8E8E8),
    keyword = Color(0xFFFFFFFF),
    controlKeyword = Color(0xFFFFFFFF),
    typeName = Color(0xFFF0F0F0),
    function = Color(0xFFF2F2F2),
    variable = Color(0xFFD4D4D4),
    string = Color(0xFFB5B5B5),
    escape = Color(0xFFE2E2E2),
    number = Color(0xFFECECEC),
    comment = Color(0xFF6C6C6C),
    operator = Color(0xFF9E9E9E),
    punctuation = Color(0xFF8C8C8C),
    property = Color(0xFFCFCFCF),
    tag = Color(0xFFFFFFFF),
    attribute = Color(0xFFB8B8B8),
    selector = Color(0xFFE5E5E5),
    constant = Color(0xFFF5F5F5),
    builtIn = Color(0xFFE0E0E0),
    annotation = Color(0xFFC2C2C2),
    gutterText = Color(0xFF5A5A5A),
    currentLineBg = AxDarkCurrentLine,
    bracketMatchBg = Color(0xFF333333),
    searchMatchBg = Color(0xFF424242),
    invisibleChar = Color(0xFF454545),
)

val LightSyntaxColors = AxSyntaxColors(
    plain = Color(0xFF1F1F1F),
    keyword = Color(0xFF000000),
    controlKeyword = Color(0xFF000000),
    typeName = Color(0xFF141414),
    function = Color(0xFF141414),
    variable = Color(0xFF333333),
    string = Color(0xFF545454),
    escape = Color(0xFF222222),
    number = Color(0xFF262626),
    comment = Color(0xFF999999),
    operator = Color(0xFF666666),
    punctuation = Color(0xFF777777),
    property = Color(0xFF3B3B3B),
    tag = Color(0xFF000000),
    attribute = Color(0xFF525252),
    selector = Color(0xFF1F1F1F),
    constant = Color(0xFF0D0D0D),
    builtIn = Color(0xFF2E2E2E),
    annotation = Color(0xFF4A4A4A),
    gutterText = Color(0xFF9A9A9A),
    currentLineBg = AxLightCurrentLine,
    bracketMatchBg = Color(0xFFCCCCCC),
    searchMatchBg = Color(0xFFD9D9D9),
    invisibleChar = Color(0xFFBFBFBF),
)

// Vibrant professional palettes (DEFAULT — crisp distinct colors on monochrome Ax-Edit chrome)
val DarkVibrantSyntaxColors = AxSyntaxColors(
    plain = Color(0xFFE6EDF3),
    keyword = Color(0xFFFF7B72),
    controlKeyword = Color(0xFFD2A8FF),
    typeName = Color(0xFFFFA657),
    function = Color(0xFF79C0FF),
    variable = Color(0xFFE6EDF3),
    string = Color(0xFFA5D6FF),
    escape = Color(0xFFFFD580),
    number = Color(0xFF7EE787),
    comment = Color(0xFF768390),
    operator = Color(0xFFC9D1D9),
    punctuation = Color(0xFF8B949E),
    property = Color(0xFF79C0FF),
    tag = Color(0xFF7EE787),
    attribute = Color(0xFFD2A8FF),
    selector = Color(0xFFFFA657),
    constant = Color(0xFFFFA657),
    builtIn = Color(0xFF56D4DD),
    annotation = Color(0xFFE3B341),
    gutterText = Color(0xFF606872),
    currentLineBg = AxDarkCurrentLine,
    bracketMatchBg = Color(0xFF2F3E4E),
    searchMatchBg = Color(0xFF52441A),
    invisibleChar = Color(0xFF3E444D),
)

val LightVibrantSyntaxColors = AxSyntaxColors(
    plain = Color(0xFF1F2328),
    keyword = Color(0xFFCF222E),
    controlKeyword = Color(0xFF8250DF),
    typeName = Color(0xFF953800),
    function = Color(0xFF0550AE),
    variable = Color(0xFF1F2328),
    string = Color(0xFF0A3069),
    escape = Color(0xFF9A6700),
    number = Color(0xFF116329),
    comment = Color(0xFF6E7781),
    operator = Color(0xFF24292F),
    punctuation = Color(0xFF57606A),
    property = Color(0xFF0550AE),
    tag = Color(0xFF116329),
    attribute = Color(0xFF8250DF),
    selector = Color(0xFF953800),
    constant = Color(0xFF953800),
    builtIn = Color(0xFF1B7C83),
    annotation = Color(0xFF9A6700),
    gutterText = Color(0xFF8C959F),
    currentLineBg = AxLightCurrentLine,
    bracketMatchBg = Color(0xFFD1E4FA),
    searchMatchBg = Color(0xFFFFEB99),
    invisibleChar = Color(0xFFC2C8CE),
)

// Soft muted palettes (low eye strain)
val DarkSoftSyntaxColors = AxSyntaxColors(
    plain = Color(0xFFDCE0E5),
    keyword = Color(0xFFE5989B),
    controlKeyword = Color(0xFFC3AED6),
    typeName = Color(0xFFE9C46A),
    function = Color(0xFF8ECAE6),
    variable = Color(0xFFD6DBE0),
    string = Color(0xFFA3C9A8),
    escape = Color(0xFFF2CC8F),
    number = Color(0xFF90BE6D),
    comment = Color(0xFF6F7780),
    operator = Color(0xFFA8B0B8),
    punctuation = Color(0xFF838B94),
    property = Color(0xFF98C1D9),
    tag = Color(0xFFA3C9A8),
    attribute = Color(0xFFC3AED6),
    selector = Color(0xFFE9C46A),
    constant = Color(0xFFF2B880),
    builtIn = Color(0xFF84B6C4),
    annotation = Color(0xFFDDB892),
    gutterText = Color(0xFF5A6169),
    currentLineBg = AxDarkCurrentLine,
    bracketMatchBg = Color(0xFF2D353C),
    searchMatchBg = Color(0xFF474029),
    invisibleChar = Color(0xFF40464C),
)

val LightSoftSyntaxColors = AxSyntaxColors(
    plain = Color(0xFF2D3136),
    keyword = Color(0xFFA44A52),
    controlKeyword = Color(0xFF6E5792),
    typeName = Color(0xFF8C6239),
    function = Color(0xFF2E6B8A),
    variable = Color(0xFF3A4046),
    string = Color(0xFF3B6E4C),
    escape = Color(0xFF8D6E2E),
    number = Color(0xFF4E7A42),
    comment = Color(0xFF8A9199),
    operator = Color(0xFF5C646D),
    punctuation = Color(0xFF737B84),
    property = Color(0xFF3C6E8F),
    tag = Color(0xFF3B6E4C),
    attribute = Color(0xFF6E5792),
    selector = Color(0xFF8C6239),
    constant = Color(0xFF9E5A36),
    builtIn = Color(0xFF2F727A),
    annotation = Color(0xFF8A6533),
    gutterText = Color(0xFF9AA1A8),
    currentLineBg = AxLightCurrentLine,
    bracketMatchBg = Color(0xFFD9E3EB),
    searchMatchBg = Color(0xFFF2E2A9),
    invisibleChar = Color(0xFFC5CBD1),
)

fun syntaxColorsFor(darkTheme: Boolean, theme: SyntaxTheme): AxSyntaxColors = when (theme) {
    SyntaxTheme.AX_VIBRANT -> if (darkTheme) DarkVibrantSyntaxColors else LightVibrantSyntaxColors
    SyntaxTheme.AX_SOFT -> if (darkTheme) DarkSoftSyntaxColors else LightSoftSyntaxColors
    SyntaxTheme.AX_MONOCHROME -> if (darkTheme) DarkSyntaxColors else LightSyntaxColors
}
