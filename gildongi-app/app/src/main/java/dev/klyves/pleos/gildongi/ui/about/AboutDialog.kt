package dev.klyves.pleos.gildongi.ui.about

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.android.gms.oss.licenses.v2.OssLicensesMenuActivity
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.popups.PleosPopup
import dev.klyves.pleos.designsystem.components.popups.PleosPopupSize
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.ui.notices.ConfigureLibraryNoticeTheme
import dev.klyves.pleos.gildongi.ui.notices.FontLicenseContent
import dev.klyves.pleos.gildongi.ui.notices.LicenseMenuContent

private enum class AboutPage { INTRO, NOTICES, FONT }

/** Home stays composed underneath; all local information pages share one popup window. */
@Composable
fun AboutDialog(onClose: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(AboutPage.INTRO) }
    val scrollState = key(page) { rememberScrollState() }
    val context = LocalContext.current
    val back: () -> Unit = {
        when (page) {
            AboutPage.INTRO -> onClose()
            AboutPage.NOTICES -> page = AboutPage.INTRO
            AboutPage.FONT -> page = AboutPage.NOTICES
        }
    }
    val previousText = if (page ==
        AboutPage.INTRO
    ) {
        null
    } else {
        stringResource(R.string.about_previous)
    }
    ConfigureLibraryNoticeTheme()
    PleosPopup(
        title = stringResource(
            when (page) {
                AboutPage.INTRO -> R.string.about_title
                AboutPage.NOTICES -> R.string.open_source_notices
                AboutPage.FONT -> R.string.font_license
            },
        ),
        onDismissRequest = back,
        confirmText = stringResource(R.string.close_notice),
        onConfirm = onClose,
        modifier = Modifier.testTag("about-dialog"),
        secondaryText = previousText,
        onSecondary = back,
        size = if (page == AboutPage.FONT) PleosPopupSize.Large else PleosPopupSize.Medium,
        bodyModifier = Modifier.testTag("about-dialog-body"),
        bodyScrollState = scrollState,
    ) {
        when (page) {
            AboutPage.INTRO -> AboutContent(onOpenNotices = { page = AboutPage.NOTICES })
            AboutPage.NOTICES -> LicenseMenuContent(
                onOpenLibraries = {
                    context.startActivity(Intent(context, OssLicensesMenuActivity::class.java))
                },
                onOpenFont = { page = AboutPage.FONT },
            )
            AboutPage.FONT -> FontLicenseContent()
        }
    }
}

@Composable
private fun AboutContent(onOpenNotices: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember(context) {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph),
        modifier = Modifier.testTag("about-intro"),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painterResource(R.drawable.ic_launcher),
                contentDescription = null,
                modifier = Modifier.size(80.dp).clip(MaterialTheme.shapes.small),
            )
            Column {
                Text(stringResource(R.string.app_name), style = PleosTextStyles.heading)
                Text(
                    stringResource(R.string.about_version, versionName),
                    style = PleosTextStyles.caption,
                    color = PleosTheme.colors.onSurfaceTertiary,
                )
            }
        }
        Text(stringResource(R.string.about_description), style = PleosTextStyles.body)
        PleosButton(
            text = stringResource(R.string.open_source_notices),
            onClick = onOpenNotices,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
