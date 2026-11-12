package dev.klyves.pleos.gildongi.ui.cards

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import coil3.compose.AsyncImage
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.agent.contract.PhotoSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePhoto
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiPhotoImages

internal data class CardPhoto(val key: String, val photo: PlacePhoto)
internal val LocalCardPhoto = staticCompositionLocalOf<CardPhoto?> { null }

@Composable
internal fun RecommendationPhotoImage(photo: PlacePhoto, placeName: String) {
    val images = LocalGildongiPhotoImages.current ?: return
    key(photo) {
        val context = LocalContext.current
        var loaded by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        val request = remember(context, photo) { images.request(context, photo) }
        if (!failed) {
            AsyncImage(
                model = request,
                imageLoader = images.loader(context),
                contentDescription = stringResource(
                    R.string.recommendation_photo_description,
                    placeName,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp).then(
                    if (loaded) Modifier.testTag("recommendation-place-photo") else Modifier,
                ),
                contentScale = ContentScale.Fit,
                onSuccess = { loaded = true },
                onError = { failed = true },
            )
        }
        if (loaded && !failed) {
            val author = HtmlCompat.fromHtml(photo.authorHtml, HtmlCompat.FROM_HTML_MODE_LEGACY)
                .toString().trim()
            Text(
                buildAnnotatedString {
                    val credit = if (photo.source == PhotoSource.TOUR_API) {
                        R.string.recommendation_photo_tour_credit
                    } else {
                        R.string.recommendation_photo_credit
                    }
                    append(stringResource(credit, author))
                    append(" · ")
                    withLink(LinkAnnotation.Url(photo.sourceUrl)) {
                        append(stringResource(R.string.recommendation_photo_source))
                    }
                    append(" · ")
                    withLink(LinkAnnotation.Url(photo.licenseUrl)) { append(photo.license) }
                },
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.testTag("recommendation-photo-credit"),
            )
        }
    }
}
