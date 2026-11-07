package dev.klyves.pleos.gildongi.ui.notices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.google.android.gms.oss.licenses.v2.OssLicensesMenuActivity
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Content slots only: these never create or stack their own Dialog. */
@Composable
internal fun LicenseMenuContent(onOpenLibraries: () -> Unit, onOpenFont: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph),
        modifier = Modifier.testTag("license-menu"),
    ) {
        Text(
            stringResource(R.string.open_source_notices_description),
            style = PleosTextStyles.supporting,
        )
        PleosButton(
            stringResource(R.string.library_licenses),
            onOpenLibraries,
            Modifier.fillMaxWidth(),
        )
        PleosButton(stringResource(R.string.font_license), onOpenFont, Modifier.fillMaxWidth())
    }
}

@Composable
internal fun ConfigureLibraryNoticeTheme() {
    PleosTheme(darkTheme = false) {
        val lightColors = MaterialTheme.colorScheme
        PleosTheme(darkTheme = true) {
            val darkColors = MaterialTheme.colorScheme
            val typography = MaterialTheme.typography
            SideEffect {
                OssLicensesMenuActivity.setTheme(lightColors, darkColors, typography)
            }
        }
    }
}

@Composable
internal fun FontLicenseContent() {
    val assets = LocalContext.current.assets
    val license by produceState<Result<String>?>(initialValue = null, key1 = assets) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                assets.open("licenses/AstaSans-OFL.txt").bufferedReader(Charsets.UTF_8).use {
                    it.readText()
                }
            }
        }
    }
    val result = license
    when {
        result == null -> CircularProgressIndicator()
        result.isFailure -> Text(
            stringResource(R.string.font_license_unavailable),
            style = PleosTextStyles.supporting,
        )
        else -> SelectionContainer {
            Text(
                text = result.getOrThrow(),
                style = PleosTextStyles.supporting,
                modifier = Modifier.fillMaxWidth().testTag("font-license-content"),
            )
        }
    }
}
