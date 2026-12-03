package com.example.travelsmartmenu.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.travelsmartmenu.data.Dish
import com.example.travelsmartmenu.domain.UnderstoodLine
import com.example.travelsmartmenu.ui.AppViewModelProvider
import com.example.travelsmartmenu.ui.common.Card
import com.example.travelsmartmenu.ui.common.CategoryIcon
import com.example.travelsmartmenu.ui.common.FlavourChips
import com.example.travelsmartmenu.ui.common.SectionLabel
import com.example.travelsmartmenu.ui.common.matchLabel
import com.example.travelsmartmenu.ui.common.t
import com.example.travelsmartmenu.ui.theme.BorderLight
import com.example.travelsmartmenu.ui.theme.Cream
import com.example.travelsmartmenu.ui.theme.DarkGreen
import com.example.travelsmartmenu.ui.theme.Sage
import com.example.travelsmartmenu.ui.theme.TextFaint
import com.example.travelsmartmenu.ui.theme.TextMuted
import com.example.travelsmartmenu.ui.theme.TextStrong

@Composable
fun SearchScreen(
    onOpenDish: (Int) -> Unit,
    viewModel: SearchViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(t("Find a dish", "Caută un preparat"), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = DarkGreen)
            Text(
                t("Type Chinese (or draw it with your keyboard's handwriting mode), pinyin or English. Works offline.",
                    "Scrie în chineză (sau desenează cu tastatura de scris de mână), pinyin sau engleză. Funcționează offline."),
                fontSize = 13.sp, color = TextMuted,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = s.query,
                onValueChange = viewModel::onQuery,
                placeholder = { Text("宫保鸡丁 · gongbao · kung pao") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (s.query.isNotEmpty()) IconButton(onClick = { viewModel.onQuery("") }) {
                        Icon(Icons.Default.Clear, contentDescription = t("Clear", "Șterge"))
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                    focusedBorderColor = DarkGreen, unfocusedBorderColor = BorderLight,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (s.query.isNotBlank()) {
            s.explained?.let { u -> item { ExplainedCard(u, onOpenDish) } }
            items(s.results, key = { it.id }) { DishRow(it) { onOpenDish(it.id) } }
            if (s.results.isEmpty() && s.explained == null) item {
                Text(t("Nothing found.", "Nimic găsit."), color = TextMuted)
            }
        } else {
            item {
                Spacer(Modifier.height(6.dp))
                SectionLabel(t("Browse by region", "Răsfoiește după regiune"))
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(s.regions, key = { it.code }) { region ->
                        FilterChip(
                            selected = s.selectedRegion?.code == region.code,
                            onClick = { viewModel.selectRegion(if (s.selectedRegion?.code == region.code) null else region) },
                            label = { Text("${region.nameEn} ${region.nameZh}") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Sage, selectedLabelColor = DarkGreen),
                        )
                    }
                }
            }
            s.selectedRegion?.let { region ->
                item { Text(region.cuisine, fontSize = 13.sp, color = TextMuted) }
                items(s.regionDishes, key = { it.id }) { DishRow(it) { onOpenDish(it.id) } }
                if (s.regionDishes.isEmpty()) item {
                    Text(t("No reviewed dishes for this region yet.", "Încă nu există preparate verificate pentru această regiune."),
                        fontSize = 13.sp, color = TextFaint)
                }
            }
        }
    }
}

@Composable
private fun DishRow(dish: Dish, onClick: () -> Unit) {
    Card(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(dish.category)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(dish.nameEn, fontWeight = FontWeight.Bold, color = TextStrong, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${dish.nameZh}  ·  ${dish.pinyin}", fontSize = 13.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (dish.curated) {
                    Spacer(Modifier.height(4.dp))
                    FlavourChips(dish.flavours)
                }
            }
        }
    }
}

@Composable
private fun ExplainedCard(u: UnderstoodLine, onOpenDish: (Int) -> Unit) {
    val m = u.match
    Card(color = Sage, modifier = Modifier.clickable(enabled = m.dishId != null) { m.dishId?.let(onOpenDish) }) {
        Column(Modifier.padding(12.dp)) {
            SectionLabel(matchLabel(m.type))
            Text(u.line.original, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DarkGreen)
            Text(m.breakdown.summary, fontSize = 14.sp, color = TextStrong)
            Spacer(Modifier.height(4.dp))
            FlavourChips(m.breakdown.flavours)
            for (part in m.breakdown.parts) {
                Text("${part.term}  ${part.meaning}", fontSize = 12.sp, color = TextMuted)
            }
        }
    }
}
