package dev.pleosws.ganeunjung.ui.notices

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.oss.licenses.v2.OssLicensesMenuActivity
import dev.pleosws.designsystem.components.actions.PleosButton
import dev.pleosws.designsystem.components.actions.PleosControlSize
import dev.pleosws.designsystem.theme.PleosSpacing
import dev.pleosws.designsystem.theme.PleosTextStyles
import dev.pleosws.designsystem.theme.PleosTheme
import dev.pleosws.ganeunjung.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class NoticePage { CLOSED, MENU, FONT }

@Composable
fun OpenSourceNoticesEntry(modifier: Modifier = Modifier) {
    var page by rememberSaveable { mutableStateOf(NoticePage.CLOSED) }
    val context = LocalContext.current
    ConfigureLibraryNoticeTheme()

    TextButton(onClick = { page = NoticePage.MENU }, modifier = modifier) {
        Text(stringResource(R.string.open_source_notices), style = PleosTextStyles.caption)
    }

    when (page) {
        NoticePage.CLOSED -> Unit
        NoticePage.MENU -> NoticeDialog(
            title = stringResource(R.string.open_source_notices),
            onDismiss = { page = NoticePage.CLOSED },
        ) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph),
            ) {
                Text(
                    stringResource(R.string.open_source_notices_description),
                    style = PleosTextStyles.supporting,
                )
                PleosButton(
                    text = stringResource(R.string.library_licenses),
                    onClick = {
                        context.startActivity(Intent(context, OssLicensesMenuActivity::class.java))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PleosButton(
                    text = stringResource(R.string.font_license),
                    onClick = { page = NoticePage.FONT },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        NoticePage.FONT -> FontLicenseDialog(onDismiss = { page = NoticePage.MENU })
    }
}

@Composable
private fun ConfigureLibraryNoticeTheme() {
    // Read both variants from the shared theme so the SDK screen follows the same source.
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
private fun FontLicenseDialog(onDismiss: () -> Unit) {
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

    NoticeDialog(
        title = stringResource(R.string.font_license),
        onDismiss = onDismiss,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .testTag("font-license-content"),
                    )
                }
            }
        }
    }
}

@Composable
private fun NoticeDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = modifier
                .fillMaxHeight(.85f)
                .padding(PleosSpacing.panel)
                .widthIn(max = 1040.dp)
                .fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(PleosSpacing.panel),
                verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph),
            ) {
                Text(title, style = PleosTextStyles.section)
                content()
                PleosButton(
                    text = stringResource(R.string.close_notice),
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End),
                    size = PleosControlSize.Small,
                )
            }
        }
    }
}
