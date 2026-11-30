package com.sourabh.jarvistube.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.sourabh.jarvistube.R

/**
 * The app's font, chosen in Settings › Appearance › Font. Poppins, Inter, Montserrat and Nunito
 * are bundled (Google Fonts, Open Font License); the rest are fonts every Android phone has.
 */
@OptIn(ExperimentalTextApi::class)
enum class AppFont(val key: String, val title: String, val note: String) {
    Phone("phone", "Phone default", "Your phone's own font"),
    Poppins("poppins", "Poppins", "Round and friendly"),
    Inter("inter", "Inter", "Crisp and modern"),
    Montserrat("montserrat", "Montserrat", "Bold and geometric"),
    Nunito("nunito", "Nunito", "Soft and rounded"),
    Condensed("condensed", "Condensed", "Narrow: more words per line"),
    Serif("serif", "Serif", "Classic, like a book"),
    Mono("mono", "Monospace", "Typewriter style");

    val family: FontFamily by lazy {
        when (this) {
            Phone -> FontFamily.Default
            Poppins -> FontFamily(
                Font(R.font.poppins_regular, FontWeight.Normal),
                Font(R.font.poppins_medium, FontWeight.Medium),
                Font(R.font.poppins_semibold, FontWeight.SemiBold),
                Font(R.font.poppins_bold, FontWeight.Bold)
            )
            Inter -> variable(R.font.inter)
            Montserrat -> variable(R.font.montserrat)
            Nunito -> variable(R.font.nunito)
            Condensed -> FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL))
            Serif -> FontFamily.Serif
            Mono -> FontFamily.Monospace
        }
    }

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: Phone

        /** One variable-font file, used at each weight the app needs. */
        private fun variable(res: Int) = FontFamily(
            listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.Black).map { w ->
                Font(res, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
            }
        )
    }
}

/** [base] with every text style in [family]. */
fun Typography.withFont(family: FontFamily): Typography {
    if (family == FontFamily.Default) return this
    return Typography(
        displayLarge = displayLarge.copy(fontFamily = family),
        displayMedium = displayMedium.copy(fontFamily = family),
        displaySmall = displaySmall.copy(fontFamily = family),
        headlineLarge = headlineLarge.copy(fontFamily = family),
        headlineMedium = headlineMedium.copy(fontFamily = family),
        headlineSmall = headlineSmall.copy(fontFamily = family),
        titleLarge = titleLarge.copy(fontFamily = family),
        titleMedium = titleMedium.copy(fontFamily = family),
        titleSmall = titleSmall.copy(fontFamily = family),
        bodyLarge = bodyLarge.copy(fontFamily = family),
        bodyMedium = bodyMedium.copy(fontFamily = family),
        bodySmall = bodySmall.copy(fontFamily = family),
        labelLarge = labelLarge.copy(fontFamily = family),
        labelMedium = labelMedium.copy(fontFamily = family),
        labelSmall = labelSmall.copy(fontFamily = family)
    )
}
