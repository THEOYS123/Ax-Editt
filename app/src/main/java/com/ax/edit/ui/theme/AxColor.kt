package com.ax.edit.ui.theme

import androidx.compose.ui.graphics.Color

// Ax-Edit Dark Theme (DEFAULT) — strictly monochrome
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

// Ax-Edit Light Theme — strictly monochrome
val AxLightBackground = Color(0xFFFFFFFF)
val AxLightSurfacePrimary = Color(0xFFF5F5F5)
val AxLightSurfaceSecondary = Color(0xFFEBEBEB)
val AxLightBorder = Color(0xFFDADADA)
val AxLightTextPrimary = Color(0xFF111111)
val AxLightTextSecondary = Color(0xFF666666)
val AxLightDisabled = Color(0xFFA0A0A0)
val AxLightCurrentLine = Color(0xFFF0F0F0)
val AxLightSearchHighlight = Color(0xFFD4D4D4)

// Monochrome tonal syntax palette
data class AxSyntaxColors(
    val plain: Color,
    val keyword: Color,
    val function: Color,
    val variable: Color,
    val string: Color,
    val number: Color,
    val comment: Color,
    val operator: Color,
    val property: Color,
    val tag: Color,
    val attribute: Color,
    val constant: Color,
    val builtIn: Color,
    val gutterText: Color,
    val currentLineBg: Color,
    val bracketMatchBg: Color,
    val searchMatchBg: Color,
    val invisibleChar: Color,
)

val DarkSyntaxColors = AxSyntaxColors(
    plain = Color(0xFFE8E8E8),
    keyword = Color(0xFFFFFFFF),
    function = Color(0xFFF2F2F2),
    variable = Color(0xFFD6D6D6),
    string = Color(0xFFBDBDBD),
    number = Color(0xFFEDEDED),
    comment = Color(0xFF6E6E6E),
    operator = Color(0xFF9C9C9C),
    property = Color(0xFFCFCFCF),
    tag = Color(0xFFFFFFFF),
    attribute = Color(0xFFB8B8B8),
    constant = Color(0xFFF5F5F5),
    builtIn = Color(0xFFE0E0E0),
    gutterText = Color(0xFF5A5A5A),
    currentLineBg = AxDarkCurrentLine,
    bracketMatchBg = Color(0xFF333333),
    searchMatchBg = Color(0xFF424242),
    invisibleChar = Color(0xFF454545),
)

val LightSyntaxColors = AxSyntaxColors(
    plain = Color(0xFF1F1F1F),
    keyword = Color(0xFF000000),
    function = Color(0xFF141414),
    variable = Color(0xFF333333),
    string = Color(0xFF545454),
    number = Color(0xFF262626),
    comment = Color(0xFF999999),
    operator = Color(0xFF666666),
    property = Color(0xFF3B3B3B),
    tag = Color(0xFF000000),
    attribute = Color(0xFF525252),
    constant = Color(0xFF0D0D0D),
    builtIn = Color(0xFF2E2E2E),
    gutterText = Color(0xFF9A9A9A),
    currentLineBg = AxLightCurrentLine,
    bracketMatchBg = Color(0xFFCCCCCC),
    searchMatchBg = Color(0xFFD9D9D9),
    invisibleChar = Color(0xFFBFBFBF),
)
