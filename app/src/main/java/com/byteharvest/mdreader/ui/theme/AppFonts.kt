package com.byteharvest.mdreader.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import com.byteharvest.mdreader.R

private val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)

private val sourceSerifFont = GoogleFont("Source Serif 4")

val SourceSerifFontFamily = FontFamily(
    Font(googleFont = sourceSerifFont, fontProvider = provider, weight = FontWeight.Normal),
    Font(googleFont = sourceSerifFont, fontProvider = provider, weight = FontWeight.Bold),
    Font(googleFont = sourceSerifFont, fontProvider = provider, weight = FontWeight.Normal, style = FontStyle.Italic),
    Font(googleFont = sourceSerifFont, fontProvider = provider, weight = FontWeight.Bold, style = FontStyle.Italic),
)
