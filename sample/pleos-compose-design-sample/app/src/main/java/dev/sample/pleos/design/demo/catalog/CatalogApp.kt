package dev.sample.pleos.design.demo.catalog

import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.sample.pleos.design.demo.R
import dev.sample.pleos.design.demo.catalog.data.CatalogCategories
import dev.sample.pleos.design.demo.catalog.data.CatalogEntries
import dev.sample.pleos.design.demo.catalog.data.CatalogEntry
import dev.sample.pleos.design.demo.catalog.ui.CatalogHome
import dev.sample.pleos.design.demo.catalog.ui.CatalogLayout
import dev.sample.pleos.design.demo.catalog.ui.StatusBadge
import dev.sample.pleos.design.demo.demos.actions.BasicButtonDemo
import dev.sample.pleos.design.demo.demos.actions.IconButtonDemo
import dev.sample.pleos.design.demo.demos.actions.ToggleButtonDemo
import dev.sample.pleos.design.demo.demos.a2ui.A2uiDemo
import dev.sample.pleos.design.demo.demos.controllers.SliderDemo
import dev.sample.pleos.design.demo.demos.fields.TextFieldDemo
import dev.sample.pleos.design.demo.demos.foundations.ColorsDemo
import dev.sample.pleos.design.demo.demos.foundations.TypographyDemo
import dev.sample.pleos.design.demo.demos.layout.PanelDemo
import dev.sample.pleos.design.demo.demos.popups.SystemPopupDemo
import dev.sample.pleos.design.demo.demos.selections.CheckboxDemo
import dev.sample.pleos.design.demo.demos.selections.SwitchDemo
import dev.sample.pleos.design.demo.demos.tabs.TabsDemo

private val ThemeModes = listOf("시스템", "주간", "야간")

@Composable
fun CatalogApp() {
    var themeMode by rememberSaveable { mutableIntStateOf(0) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val entry = CatalogEntries.firstOrNull { it.id == selectedId && it.status.isAvailable }
    val guideCount = CatalogEntries.count { it.official }
    val availableGuideCount = CatalogEntries.count { it.official && it.status.isAvailable }
    val extraCount = CatalogEntries.count { !it.official && it.status.isAvailable }
    val dark = when (themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val view = LocalView.current
    val automotive = remember(view) { view.context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE) }
    if (!automotive) {
        SideEffect {
            (view.context as? Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
    }
    BackHandler(enabled = entry != null) { selectedId = null }
    val savedScreens = rememberSaveableStateHolder()
    PleosTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize().testTag(if (dark) "theme-dark" else "theme-light"), color = PleosTheme.colors.background) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 32.dp)) {
                CatalogHeader(
                    title = entry?.title ?: "컴포넌트 카탈로그",
                    subtitle = if (entry == null) "가이드 $availableGuideCount/$guideCount · 기초 및 샘플 $extraCount"
                        else CatalogCategories.first { it.id == entry.categoryId }.title,
                    showBack = entry != null,
                    onBack = { selectedId = null },
                    mode = ThemeModes[themeMode],
                    onCycleTheme = { themeMode = (themeMode + 1) % ThemeModes.size },
                )
                Box(Modifier.weight(1f)) {
                    if (entry == null) {
                        savedScreens.SaveableStateProvider("home") {
                            CatalogHome { selectedId = it.id }
                        }
                    } else {
                        savedScreens.SaveableStateProvider("demo-${entry.id}") {
                            ComponentDetail(entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogHeader(title: String, subtitle: String, showBack: Boolean, onBack: () -> Unit,
    mode: String, onCycleTheme: () -> Unit) {
    val back: @Composable () -> Unit = {
        if (showBack) TextButton(onClick = onBack,
            modifier = Modifier.heightIn(min = CatalogLayout.touchTarget).testTag("catalog-back")) {
            Icon(painterResource(R.drawable.ic_catalog_back), null, Modifier.size(CatalogLayout.iconSize))
            Text("목록", style = PleosTextStyles.body)
        }
    }
    val theme: @Composable () -> Unit = {
        OutlinedButton(onClick = onCycleTheme,
            modifier = Modifier.heightIn(min = CatalogLayout.touchTarget).testTag("theme-cycle")) {
            Text(mode, style = PleosTextStyles.body)
        }
    }
    val heading: @Composable () -> Unit = {
        Text(title, style = PleosTextStyles.heading, modifier = Modifier.testTag("catalog-title"))
        Text(subtitle, style = PleosTextStyles.supporting, color = PleosTheme.colors.onSurfaceVariant)
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
        if (maxWidth >= 900.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically) {
                back()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PleosSpacing.heading)) { heading() }
                theme()
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    back()
                    Spacer(Modifier.weight(1f))
                    theme()
                }
                Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.heading)) { heading() }
            }
        }
    }
}

@Composable
private fun ComponentDetail(entry: CatalogEntry) {
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxSize().testTag("detail-${entry.id}")) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("detail-content").padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(PleosSpacing.section)) {
            BoxWithConstraints {
                if (maxWidth >= 1000.dp) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        StatusBadge(entry.status)
                        Text(entry.description, Modifier.weight(1f), style = PleosTextStyles.supporting)
                        entry.guideUrl?.let { url ->
                            TextButton(onClick = { uri.openUri(url) }, modifier = Modifier.heightIn(min = CatalogLayout.touchTarget)) {
                                Text("공식 가이드 ↗", style = PleosTextStyles.caption)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph)) {
                        StatusBadge(entry.status)
                        Text(entry.description, style = PleosTextStyles.supporting)
                        entry.guideUrl?.let { url ->
                            TextButton(onClick = { uri.openUri(url) }, modifier = Modifier.heightIn(min = CatalogLayout.touchTarget)) {
                                Text("공식 가이드 ↗", style = PleosTextStyles.caption)
                            }
                        }
                    }
                }
            }
            when (entry.id) {
                "a2ui-components" -> A2uiDemo()
                "basic-button" -> BasicButtonDemo()
                "icon-button" -> IconButtonDemo()
                "toggle-button" -> ToggleButtonDemo()
                "text-field" -> TextFieldDemo()
                "checkbox" -> CheckboxDemo()
                "switch" -> SwitchDemo()
                "slider" -> SliderDemo()
                "tabs" -> TabsDemo()
                "panel" -> PanelDemo()
                "system-popup" -> SystemPopupDemo()
                "colors" -> ColorsDemo()
                "typography" -> TypographyDemo()
            }
            entry.sourcePath?.let { source ->
                Text("소스 · $source", style = PleosTextStyles.caption, color = PleosTheme.colors.onSurfaceVariant)
            }
        }
    }
}
