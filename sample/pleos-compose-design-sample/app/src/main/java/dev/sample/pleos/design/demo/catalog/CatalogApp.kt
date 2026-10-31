package dev.sample.pleos.design.demo.catalog

import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.sample.pleos.design.demo.catalog.data.CatalogCategories
import dev.sample.pleos.design.demo.catalog.data.CatalogEntries
import dev.sample.pleos.design.demo.catalog.data.CatalogEntry
import dev.sample.pleos.design.demo.catalog.ui.CatalogHome
import dev.sample.pleos.design.demo.catalog.ui.StatusBadge
import dev.sample.pleos.design.demo.demos.actions.BasicButtonDemo
import dev.sample.pleos.design.demo.demos.actions.ToggleButtonDemo
import dev.sample.pleos.design.demo.demos.controllers.SliderDemo
import dev.sample.pleos.design.demo.demos.fields.TextFieldDemo
import dev.sample.pleos.design.demo.demos.foundations.ColorsDemo
import dev.sample.pleos.design.demo.demos.foundations.TypographyDemo
import dev.sample.pleos.design.demo.demos.layout.PanelDemo
import dev.sample.pleos.design.demo.demos.selections.CheckboxDemo
import dev.sample.pleos.design.demo.demos.selections.SwitchDemo
import dev.sample.pleos.design.demo.demos.tabs.TabsDemo
import dev.sample.pleos.design.ui.theme.PleosTheme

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
            Column(Modifier.safeDrawingPadding().padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (entry != null) TextButton(onClick = { selectedId = null }, modifier = Modifier.testTag("catalog-back")) {
                        Text("‹ 목록", fontSize = 20.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(entry?.title ?: "컴포넌트 카탈로그", style = MaterialTheme.typography.titleSmall)
                        Text(if (entry == null) "가이드 $availableGuideCount/$guideCount · 기초 및 샘플 $extraCount" else
                            CatalogCategories.first { it.id == entry.categoryId }.title,
                            style = MaterialTheme.typography.labelSmall, color = PleosTheme.colors.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { themeMode = (themeMode + 1) % ThemeModes.size }, modifier = Modifier.testTag("theme-cycle")) {
                        Text(ThemeModes[themeMode], fontSize = 20.sp)
                    }
                }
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
private fun ComponentDetail(entry: CatalogEntry) {
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxSize().testTag("detail-${entry.id}")) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("detail-content").padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusBadge(entry.status)
                Text(entry.description, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                entry.guideUrl?.let { url ->
                    TextButton(onClick = { uri.openUri(url) }) { Text("공식 가이드 ↗", fontSize = 18.sp) }
                }
            }
            when (entry.id) {
                "basic-button" -> BasicButtonDemo()
                "toggle-button" -> ToggleButtonDemo()
                "text-field" -> TextFieldDemo()
                "checkbox" -> CheckboxDemo()
                "switch" -> SwitchDemo()
                "slider" -> SliderDemo()
                "tabs" -> TabsDemo()
                "panel" -> PanelDemo()
                "colors" -> ColorsDemo()
                "typography" -> TypographyDemo()
            }
            entry.sourcePath?.let { source ->
                Text("소스 · $source", style = MaterialTheme.typography.labelSmall, color = PleosTheme.colors.onSurfaceVariant)
            }
        }
    }
}
