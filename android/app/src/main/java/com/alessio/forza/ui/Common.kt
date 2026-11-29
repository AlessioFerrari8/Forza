package com.alessio.forza.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.toString
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.domain.Units
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer non fornito" ) }
// True = show and enter weights in pounds (data is always stored in kg)
val LocalUseLb = staticCompositionLocalOf { false }

@Composable
inline fun <reified VM : ViewModel> forzaViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val c = LocalContainer.current
    return viewModel(key = key, factory = viewModelFactory { initializer { create(c) } })
}


// lb or kg
@Composable
@ReadOnlyComposable
fun weightUnit(): String = stringResource(if (LocalUseLb.current) R.string.unit_lb else R.string.unit_kg)

// weight in kg -> text in the chosen unit (without the unit)
@Composable
@ReadOnlyComposable
fun fmtWeight(kg: Double?): String {
    if (kg == null) return "-"
    return Units.format(Units.toDisplay(kg, LocalUseLb.current))
}

fun fmtInt(v: Double): String = Math.round(v).toString()

@Composable
@ReadOnlyComposable
fun fmtDate(d: LocalDate): String {
    val loc = LocalConfiguration.current.locales[0]
    return d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(loc))
}


@Composable
@ReadOnlyComposable
fun fmtShortDate(d: LocalDate): String {
    val loc = LocalConfiguration.current.locales[0]
    return d.format(DateTimeFormatter.ofPattern("d MMM", loc))
}


fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

fun today(): LocalDate = LocalDate.now()

fun fmtDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

fun parseDecimal(s: String): Double? = s.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }