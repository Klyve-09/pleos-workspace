package dev.sample.pleos.design.demo.catalog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.components.selections.PleosCheckbox
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.sample.pleos.design.demo.R
import dev.sample.pleos.design.demo.catalog.data.CatalogCategories
import dev.sample.pleos.design.demo.catalog.data.CatalogEntries
import dev.sample.pleos.design.demo.catalog.data.CatalogEntry
import dev.sample.pleos.design.demo.catalog.data.ImplementationStatus

@Composable
fun CatalogHome(onSelect: (CatalogEntry) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("all") }
    var implementedOnly by rememberSaveable { mutableStateOf(true) }
    val focus = LocalFocusManager.current
    val filtered = remember(query, category, implementedOnly) {
        val search = query.trim()
        CatalogEntries.filter { entry ->
            (category == "all" || entry.categoryId == category) &&
                (!implementedOnly || entry.status.isAvailable) &&
                listOf(entry.title, entry.description, entry.searchTerms).any { it.contains(search, ignoreCase = true) }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().testTag("catalog-home")) {
        val wide = this.maxWidth >= CatalogLayout.sidebarBreakpoint
        val twoColumns = this.maxWidth >= CatalogLayout.twoColumnBreakpoint
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            if (wide) CategorySidebar(category, { category = it }, Modifier.width(CatalogLayout.sidebarWidth))
            Column(Modifier.weight(1f)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = CatalogLayout.touchTarget).testTag("catalog-search"),
                    label = { Text("컴포넌트 검색", style = PleosTextStyles.caption) },
                    textStyle = PleosTextStyles.body, singleLine = true,
                    leadingIcon = {
                        Icon(painterResource(R.drawable.ic_catalog_search), null, Modifier.size(CatalogLayout.iconSize))
                    },
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    trailingIcon = if (query.isNotEmpty()) ({ TextButton(onClick = { query = "" }, modifier = Modifier.heightIn(min = CatalogLayout.chipTarget)) {
                        Text("지우기", style = PleosTextStyles.caption)
                    } }) else null,
                )
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    PleosCheckbox("구현된 항목만", implementedOnly, { implementedOnly = it },
                        Modifier.weight(1f).testTag("filter-implemented"))
                    Text("${filtered.size}개", style = PleosTextStyles.caption, color = PleosTheme.colors.onSurfaceVariant)
                }
                if (!wide) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(category == "all", { category = "all" }, modifier = Modifier.heightIn(min = CatalogLayout.chipTarget).testTag("category-all"),
                            label = { Text("전체", style = PleosTextStyles.caption) })
                        CatalogCategories.forEach { item ->
                            FilterChip(category == item.id, { category = item.id }, modifier = Modifier.heightIn(min = CatalogLayout.chipTarget).testTag("category-${item.id}"),
                                label = { Text(item.title, style = PleosTextStyles.caption) })
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (query.isNotBlank()) "검색 결과가 없습니다." else "이 분류에 구현된 컴포넌트가 없습니다.",
                            Modifier.testTag("catalog-empty"),
                            style = PleosTextStyles.caption)
                        TextButton(onClick = { query = ""; category = "all"; implementedOnly = true; focus.clearFocus() }) {
                            Text("전체 구현 항목 보기", style = PleosTextStyles.caption)
                        }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f).testTag("catalog-list"),
                        contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph)) {
                        CatalogCategories.forEach { group ->
                            val members = filtered.filter { it.categoryId == group.id }
                            if (members.isNotEmpty()) {
                                item(key = "heading-${group.id}") {
                                    Text(group.title, Modifier.padding(top = 24.dp, bottom = 12.dp),
                                        style = PleosTextStyles.section)
                                }
                                items(members.chunked(if (twoColumns) 2 else 1), key = { it.first().id }) { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        row.forEach { entry ->
                                            CatalogCard(entry, Modifier.weight(1f)) {
                                                focus.clearFocus()
                                                onSelect(entry)
                                            }
                                        }
                                        if (twoColumns && row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySidebar(selected: String, onSelect: (String) -> Unit, modifier: Modifier) {
    Surface(modifier, color = PleosTheme.colors.surface, shape = RoundedCornerShape(20.dp)) {
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item { CategoryRow("전체", "all", selected, onSelect) }
            items(CatalogCategories, key = { it.id }) { category ->
                CategoryRow(category.title, category.id, selected, onSelect)
            }
        }
    }
}

@Composable
private fun CategoryRow(title: String, id: String, selected: String, onSelect: (String) -> Unit) {
    val members = CatalogEntries.filter { id == "all" || it.categoryId == id }
    val count = members.count { it.status.isAvailable }
    Surface(
        Modifier.fillMaxWidth().testTag("category-$id").selectable(selected == id, role = Role.Tab, onClick = { onSelect(id) }),
        color = if (selected == id) PleosTheme.colors.neutral else PleosTheme.colors.surface,
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 24.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, Modifier.weight(1f), style = PleosTextStyles.body)
            Text("$count/${members.size}", style = PleosTextStyles.caption, color = PleosTheme.colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun CatalogCard(entry: CatalogEntry, modifier: Modifier, onSelect: () -> Unit) {
    val action = if (entry.status.isAvailable) Modifier.clickable(role = Role.Button, onClick = onSelect)
        else Modifier.semantics { disabled() }
    Surface(
        modifier.testTag("entry-${entry.id}").semantics(mergeDescendants = true) {}.then(action),
        color = PleosTheme.colors.surface, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, PleosTheme.colors.border),
    ) {
        Column(Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(entry.title, Modifier.weight(1f), style = PleosTextStyles.section)
                if (entry.status.isAvailable) Icon(painterResource(R.drawable.ic_catalog_forward), contentDescription = null,
                    modifier = Modifier.size(CatalogLayout.iconSize))
            }
            Text(entry.description, style = PleosTextStyles.supporting, color = PleosTheme.colors.onSurfaceVariant)
            StatusBadge(entry.status)
        }
    }
}

@Composable
fun StatusBadge(status: ImplementationStatus) {
    Surface(color = PleosTheme.colors.neutral, shape = RoundedCornerShape(8.dp)) {
        Text(status.label, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = PleosTextStyles.caption)
    }
}
