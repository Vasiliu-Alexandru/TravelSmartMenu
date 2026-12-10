package com.example.travelsmartmenu.ui.dish

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.travelsmartmenu.data.Variation
import com.example.travelsmartmenu.domain.Breakdown
import com.example.travelsmartmenu.domain.MatchType
import com.example.travelsmartmenu.domain.PartKind
import com.example.travelsmartmenu.ui.AppViewModelProvider
import com.example.travelsmartmenu.ui.common.flavourChangesText
import com.example.travelsmartmenu.ui.common.LocalRomanian
import com.example.travelsmartmenu.ui.common.displaySummary
import com.example.travelsmartmenu.ui.common.displayName
import com.example.travelsmartmenu.ui.common.displayMeaning
import com.example.travelsmartmenu.ui.common.AmberNote
import com.example.travelsmartmenu.ui.common.Card
import com.example.travelsmartmenu.ui.common.CategoryIcon
import com.example.travelsmartmenu.ui.common.FlavourBars
import com.example.travelsmartmenu.ui.common.ReasonsLine
import com.example.travelsmartmenu.ui.common.ScoreBadge
import com.example.travelsmartmenu.ui.common.SectionLabel
import com.example.travelsmartmenu.ui.common.WarningBox
import com.example.travelsmartmenu.ui.common.label
import com.example.travelsmartmenu.ui.common.matchLabel
import com.example.travelsmartmenu.ui.common.t
import com.example.travelsmartmenu.ui.theme.BorderLight
import com.example.travelsmartmenu.ui.theme.Chili
import com.example.travelsmartmenu.ui.theme.Cream
import com.example.travelsmartmenu.ui.theme.DarkGreen
import com.example.travelsmartmenu.ui.theme.Sage
import com.example.travelsmartmenu.ui.theme.TextFaint
import com.example.travelsmartmenu.ui.theme.TextMuted
import com.example.travelsmartmenu.ui.theme.TextStrong

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DishDetailScreen(
    onBack: () -> Unit,
    onAteThis: (dishId: Int?, line: Int?, variationKey: String?) -> Unit,
    viewModel: DishDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = Cream,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("Back", "Înapoi"), tint = DarkGreen)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream),
            )
        },
        bottomBar = {
            if (!s.loading) Box(Modifier.navigationBarsPadding().padding(16.dp)) {
                Button(
                    onClick = { onAteThis(s.dish?.id, viewModel.lineIndexArg(), s.selected?.key) },
                    colors = ButtonDefaults.buttonColors(containerColor = DarkGreen),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.Default.RestaurantMenu, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(t("I ate this: add to journal", "Am mâncat asta: adaugă în jurnal"), fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) { padding ->
        if (s.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = DarkGreen)
            }
            return@Scaffold
        }
        val dish = s.dish
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(dish?.category ?: s.breakdown?.category, size = 52)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(dish?.nameZh ?: s.line?.original.orEmpty(), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = DarkGreen)
                    dish?.pinyin?.let { Text(it, fontSize = 13.sp, color = TextMuted) }
                }
                ScoreBadge(s.recommendation, size = 58)
            }
            Text(t(s.title, s.titleRo), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextStrong)

            // What was printed on the menu
            s.line?.let { line ->
                Card(color = Sage) {
                    Column(Modifier.padding(12.dp)) {
                        SectionLabel(t("On the menu", "În meniu"))
                        Text(line.original + (line.price?.let { "   $it" } ?: ""), fontSize = 16.sp, color = TextStrong)
                        s.match?.let { m ->
                            if (m.type != MatchType.EXACT) {
                                Text(matchLabel(m.type), fontSize = 12.sp, color = TextMuted)
                                if (m.type == MatchType.CLOSE) AmberNote(
                                    t("The name differs slightly from \"${m.matchedName}\": the menu may have been misread.",
                                        "Numele diferă puțin de \"${m.matchedName}\": meniul poate fi citit greșit.")
                                )
                            }
                        }
                    }
                }
            }

            // Province switcher: how the dish changes from one province to another (score and flavour, live).
            if (s.variations.isNotEmpty()) ProvinceSwitcher(s, onSelect = viewModel::select)

            // Score and warnings
            s.recommendation?.let { rec ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionLabel(t("For you", "Pentru tine"))
                    if (rec.score != null) ReasonsLine(rec, max = 4)
                    else Text(t("Not enough flavour information to score this dish.",
                        "Nu sunt destule informații despre gust."), fontSize = 13.sp, color = TextMuted)
                    WarningBox(rec)
                }
            }

            // Flavour chart
            s.facts?.let { facts ->
                if (!facts.flavours.isEmpty) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(
                        s.selected?.let { t("Flavour: ${s.regions[it.regionCode]?.label()} version", "Gust: varianta ${s.regions[it.regionCode]?.label()}") }
                            ?: t("Flavour", "Gust")
                    )
                    FlavourBars(facts.flavours, compareTo = if (s.selected != null) dish?.flavours else null)
                    if (!facts.curated) AmberNote(t("Estimated from the dish name.", "Estimat din numele preparatului."))
                }
            }

            // Overview, history, ingredients
            val romanian = LocalRomanian.current
            val overview = if (romanian) dish?.ro?.overview ?: dish?.overview else dish?.overview
            val history = if (romanian) dish?.ro?.history ?: dish?.history else dish?.history
            val ingredients = if (romanian) dish?.ro?.ingredients?.ifEmpty { null } ?: dish?.ingredients.orEmpty() else dish?.ingredients.orEmpty()
            overview?.let { Text(it, fontSize = 15.sp, lineHeight = 22.sp, color = TextStrong) }
            history?.let {
                Column { SectionLabel(t("History", "Istorie")); Spacer(Modifier.height(4.dp)); Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = TextStrong) }
            }
            if (ingredients.isNotEmpty()) {
                Column {
                    SectionLabel(t("Main ingredients", "Ingrediente principale"))
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ingredients.forEach { Pill(it) }
                    }
                }
            }

            // Allergens
            s.facts?.let { facts ->
                Column {
                    SectionLabel(t("Usually contains", "De obicei conține"))
                    Spacer(Modifier.height(6.dp))
                    if (facts.allergens.isEmpty()) Text(t("No common allergens known.", "Niciun alergen comun cunoscut."), fontSize = 13.sp, color = TextMuted)
                    else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        facts.allergens.forEach { Pill(it.label(), warn = s.recommendation?.allergenHits?.contains(it) == true) }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(t("Soy sauce (soy and wheat) is used in most Chinese cooking. Always confirm allergies with staff.",
                        "Sosul de soia (soia și grâu) e folosit în majoritatea preparatelor. Confirmă mereu alergiile cu personalul."),
                        fontSize = 11.sp, color = TextFaint)
                }
            }

            // Name explained from its parts
            s.breakdown?.let { b -> if (b.parts.isNotEmpty() && (dish == null || !dish.curated)) NameParts(b) }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameParts(b: Breakdown) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel(t("What the name means", "Ce înseamnă numele"))
        for (segment in b.segments) {
            when (segment) {
                is Breakdown.Segment.Known -> if (segment.part.kind != PartKind.HEADER) Row {
                    Text(segment.part.term, fontWeight = FontWeight.Bold, color = DarkGreen, fontSize = 16.sp, modifier = Modifier.width(64.dp))
                    Text(segment.part.displayMeaning(), fontSize = 14.sp, color = TextStrong)
                }
                is Breakdown.Segment.Unknown -> Row {
                    Text(segment.text, fontWeight = FontWeight.Bold, color = TextFaint, fontSize = 16.sp, modifier = Modifier.width(64.dp))
                    Text(t("(not in the dictionary: maybe a place, person or poetic name)",
                        "(nu e în dicționar: poate un loc, o persoană sau un nume poetic)"), fontSize = 13.sp, color = TextFaint)
                }
            }
        }
        if (b.coverage < 1f) AmberNote(t("Part of the name could not be explained.", "O parte din nume nu a putut fi explicată."))
    }
}

@Composable
private fun Pill(text: String, warn: Boolean = false) {
    Text(
        text,
        fontSize = 12.sp,
        color = if (warn) Color.White else DarkGreen,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (warn) Chili else Sage)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProvinceSwitcher(s: DishDetailUiState, onSelect: (com.example.travelsmartmenu.data.Variation?) -> Unit) {
    Card(color = Sage) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(t("Same dish, different province", "Același preparat, altă provincie"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RegionChip(t("Usual", "Obișnuit"), s.selected == null) { onSelect(s.selected) }
                val repeated = s.variations.groupingBy { it.regionCode }.eachCount()
                for (v in s.variations) {
                    val region = s.regions[v.regionCode]?.label() ?: v.regionCode
                    val title = t(v.title, v.titleRo ?: v.title)
                    val label = (if (v.regionCode == s.province) "📍 " else "") +
                        if ((repeated[v.regionCode] ?: 0) > 1) "$region · $title" else region
                    RegionChip(label, s.selected?.key == v.key) { if (s.selected?.key != v.key) onSelect(v) }
                }
            }
            val selected = s.selected
            val dish = s.dish
            if (selected != null && dish != null) {
                val now = s.recommendation?.score
                val usual = s.usualScore
                if (now != null && usual != null && now != usual) {
                    Text(
                        t("Your score: $usual → $now", "Scorul tău: $usual → $now"),
                        fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (now > usual) DarkGreen else Chili,
                    )
                }
                val changes = selected.flavours.changesFrom(dish.flavours)
                if (changes.isNotEmpty()) Text(
                    t("Here it is ", "Aici e ") + flavourChangesText(changes) + t(" than usual.", " decât de obicei."),
                    fontSize = 14.sp, color = TextStrong,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t(selected.title, selected.titleRo ?: selected.title), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextStrong)
                    selected.localNameZh?.let { Text("  $it", fontSize = 14.sp, color = TextMuted) }
                }
                if (selected.regionCode == s.province) Text(t("📍 This is the version where you are.", "📍 Asta e varianta de unde ești."),
                    fontSize = 12.sp, color = Chili, fontWeight = FontWeight.SemiBold)
                Text(t(selected.description, selected.descriptionRo ?: selected.description), fontSize = 13.sp, lineHeight = 18.sp, color = TextMuted)
            } else {
                Text(t("Tap a province to see how its version changes the flavour and your score.",
                    "Atinge o provincie ca să vezi cum îi schimbă varianta gustul și scorul tău."), fontSize = 12.sp, color = TextFaint)
            }
        }
    }
}

@Composable
private fun RegionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.FilterChip(
        selected = selected, onClick = onClick, label = { Text(label, fontSize = 13.sp) },
        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
            selectedContainerColor = DarkGreen, selectedLabelColor = androidx.compose.ui.graphics.Color.White,
        ),
    )
}
