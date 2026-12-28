package pl.streakker.app

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import java.util.Locale

internal fun Context.inLanguage(tag: String): Context =
    createConfigurationContext(Configuration(resources.configuration).apply {
        setLocale(Locale.forLanguageTag(tag))
    })

/** Exercise one translation without changing the phone's language or the app preference. */
@Composable
internal fun TestLocale(tag: String, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val localized = remember(context, tag) { context.inLanguage(tag) }
    CompositionLocalProvider(
        // A configuration context has no Activity. Preserve the test Activity's launchers.
        LocalActivityResultRegistryOwner provides checkNotNull(LocalActivityResultRegistryOwner.current),
        LocalContext provides localized,
        LocalResources provides localized.resources,
        LocalConfiguration provides localized.resources.configuration,
    ) { StreakkerTheme(content) }
}
