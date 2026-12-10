package com.example.travelsmartmenu.ui.results

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.travelsmartmenu.domain.MatchType
import com.example.travelsmartmenu.ui.AppViewModelProvider
import com.example.travelsmartmenu.ui.common.flavourChangesText
import com.example.travelsmartmenu.ui.common.LocalRomanian
import com.example.travelsmartmenu.ui.common.displaySummary
import com.example.travelsmartmenu.ui.common.displayName
import com.example.travelsmartmenu.ui.common.displayMeaning
import com.example.travelsmartmenu.ui.common.label
import com.example.travelsmartmenu.ui.common.Card
import com.example.travelsmartmenu.ui.common.CategoryIcon
import com.example.travelsmartmenu.ui.common.FlavourChips
import com.example.travelsmartmenu.ui.common.ReasonsLine
import com.example.travelsmartmenu.ui.common.ScoreBadge
import com.example.travelsmartmenu.ui.common.WarningBox
import com.example.travelsmartmenu.ui.common.matchLabel
import com.example.travelsmartmenu.ui.common.t
import com.example.travelsmartmenu.ui.theme.Amber
import com.example.travelsmartmenu.ui.theme.Cream
import com.example.travelsmartmenu.ui.theme.DarkGreen
import com.example.travelsmartmenu.ui.theme.Sage
import com.example.travelsmartmenu.ui.theme.TextFaint
import com.example.travelsmartmenu.ui.theme.TextMuted
import com.example.travelsmartmenu.ui.theme.TextStrong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    onBack: () -> Unit,
    onOpenLine: (index: Int, dishId: Int?) -> Unit,
    viewModel: ResultsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = Cream,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(t("Your menu", "Meniul tău"), fontWeight = FontWeight.Bold, color = DarkGreen)
                        if (state.totalLines > 0) Text(
                            t("${state.totalLines} dishes · best for you first", "${state.totalLines} preparate · cele potrivite primele"),
                            fontSize = 12.sp, color = TextMuted,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("Back", "Înapoi"), tint = DarkGreen)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream),
            )
        },
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = DarkGreen)
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                state.province?.let { region ->
                    Text(
                        if (state.tailored) t("📍 ${region.label()}: showing local versions of dishes",
                            "📍 ${region.label()}: se afișează variantele locale")
                        else "📍 ${region.label()}",
                        fontSize = 13.sp, color = DarkGreen, fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Filters(state.filters, viewModel::setFilters)
            }
            if (state.items.isEmpty()) item {
                Text(
                    t("No dishes match these filters.", "Niciun preparat nu se potrivește filtrelor."),
                    color = TextMuted, modifier = Modifier.padding(24.dp),
                )
            }
            items(state.items, key = { it.index }) { item -> ResultCard(item) { onOpenLine(item.index, item.dishId) } }
            item {
                Text(
                    t("Allergen and diet information describes how a dish is usually made. Always check with staff.",
                        "Informațiile despre alergeni descriu cum se face de obicei preparatul. Verifică mereu cu personalul."),
                    fontSize = 11.sp, color = TextFaint, modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun Filters(filters: ResultsFilters, update: ((ResultsFilters) -> ResultsFilters) -> Unit) {
    val chips = listOf(
        Triple(t("Best for me", "Potrivite mie"), filters.sortByScore) { f: ResultsFilters -> f.copy(sortByScore = !f.sortByScore) },
        Triple(t("Hide unsuitable", "Ascunde nepotrivite"), filters.hideUnsuitable) { f: ResultsFilters -> f.copy(hideUnsuitable = !f.hideUnsuitable) },
        Triple(t("Within my spice limit", "În limita mea de picant"), filters.withinLimits) { f: ResultsFilters -> f.copy(withinLimits = !f.withinLimits) },
        Triple(t("Known dishes only", "Doar preparate cunoscute"), filters.knownOnly) { f: ResultsFilters -> f.copy(knownOnly = !f.knownOnly) },
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(chips) { (label, selected, toggle) ->
            FilterChip(
                selected = selected,
                onClick = { update(toggle) },
                label = { Text(label, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Sage, selectedLabelColor = DarkGreen),
            )
        }
    }
}

@Composable
private fun ResultCard(item: ResultItem, onClick: () -> Unit) {
    Card(Modifier.clickable(onClick = onClick)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(item.category)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(t(item.title, item.titleRo), fontWeight = FontWeight.Bold, color = TextStrong, fontSize = 15.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.printed, fontSize = 13.sp, color = TextMuted)
                        item.price?.let {
                            Spacer(Modifier.width(8.dp))
                            Text(it, fontSize = 13.sp, color = DarkGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                ScoreBadge(item.recommendation)
            }
            Spacer(Modifier.height(8.dp))
            FlavourChips(item.flavours)
            Spacer(Modifier.height(4.dp))
            ReasonsLine(item.recommendation)
            item.localVersion?.let { LocalVersionBadge(it.label(), item.localChanges) }
            if (item.matchType != MatchType.EXACT) {
                Text(matchLabel(item.matchType), fontSize = 11.sp,
                    color = if (item.matchType == MatchType.UNKNOWN || item.matchType == MatchType.CLOSE) Amber else TextFaint)
            }
            if (item.recommendation.blocked || item.recommendation.vegetarianUnconfirmed) {
                Spacer(Modifier.height(6.dp))
                WarningBox(item.recommendation)
            }
        }
    }
}

/** Makes it obvious that the card shows the version cooked where the user is, and how it differs. */
@Composable
private fun LocalVersionBadge(region: String, changes: List<Pair<com.example.travelsmartmenu.domain.Flavour, Int>>) {
    androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
    androidx.compose.material3.Surface(color = DarkGreen, shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)) {
        Text(
            "📍 " + t("Local version: $region", "Varianta locală: $region") +
                (if (changes.isNotEmpty()) " · " + flavourChangesText(changes) else ""),
            color = androidx.compose.ui.graphics.Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
