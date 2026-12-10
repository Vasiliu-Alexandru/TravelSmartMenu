package com.example.travelsmartmenu.ui.journal

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.travelsmartmenu.data.journal.JournalEntry
import com.example.travelsmartmenu.ui.AppViewModelProvider
import com.example.travelsmartmenu.ui.common.name
import com.example.travelsmartmenu.ui.common.label
import com.example.travelsmartmenu.ui.common.Card
import com.example.travelsmartmenu.ui.common.t
import com.example.travelsmartmenu.ui.theme.Amber
import com.example.travelsmartmenu.ui.theme.Chili
import com.example.travelsmartmenu.ui.theme.Cream
import com.example.travelsmartmenu.ui.theme.DarkGreen
import com.example.travelsmartmenu.ui.theme.Sage
import com.example.travelsmartmenu.ui.theme.TextFaint
import com.example.travelsmartmenu.ui.theme.TextMuted
import com.example.travelsmartmenu.ui.theme.TextStrong
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(
    onOpenEntry: (Long) -> Unit,
    onAdd: () -> Unit,
    viewModel: JournalViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedText = t("Entry deleted", "Intrare ștearsă")
    val undoText = t("Undo", "Anulează")
    val romanian = com.example.travelsmartmenu.ui.common.LocalRomanian.current

    Scaffold(
        containerColor = Cream,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd, containerColor = DarkGreen, contentColor = Color.White) {
                Icon(Icons.Default.Add, contentDescription = t("Add a meal", "Adaugă o masă"))
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).statusBarsPadding().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(16.dp))
            Text(t("Meal journal", "Jurnal culinar"), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = DarkGreen)
            val provinces = s.mealsPerProvince.size
            Text(
                t(
                    "${s.entries.size} ${if (s.entries.size == 1) "dish" else "dishes"} · $provinces ${if (provinces == 1) "province" else "provinces"}",
                    "${s.entries.size} ${if (s.entries.size == 1) "preparat" else "preparate"} · $provinces ${if (provinces == 1) "provincie" else "provincii"}",
                ),
                fontSize = 13.sp, color = TextMuted,
            )
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !s.showMap, onClick = { viewModel.showMap(false) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    colors = SegmentedButtonDefaults.colors(activeContainerColor = Sage, activeContentColor = DarkGreen),
                ) { Text(t("List", "Listă")) }
                SegmentedButton(
                    selected = s.showMap, onClick = { viewModel.showMap(true) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    colors = SegmentedButtonDefaults.colors(activeContainerColor = Sage, activeContentColor = DarkGreen),
                ) { Text(t("Map", "Hartă")) }
            }
            Spacer(Modifier.height(10.dp))

            if (s.showMap) {
                Card(Modifier.weight(1f).padding(bottom = 80.dp)) {
                    Box(Modifier.fillMaxSize().background(Color(0xFFEAF1F4))) {
                        ChinaMap(
                            shapes = s.shapes,
                            mealsPerProvince = s.mealsPerProvince,
                            entries = s.entries,
                            regionLabel = { code -> s.regions[code]?.name(romanian) ?: code },
                            onPinClick = { onOpenEntry(it.id) },
                        )
                        Text(
                            t("Pinch to zoom · tap a pin", "Ciupește pentru zoom · atinge un pin"),
                            fontSize = 11.sp, color = TextFaint,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
                        )
                    }
                }
            } else if (s.entries.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        t("No meals yet. Open a dish and tap \"I ate this\", or add one with +.",
                            "Nicio masă încă. Deschide un preparat și apasă \"Am mâncat asta\" sau adaugă cu +."),
                        color = TextMuted, textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(s.entries, key = { it.id }) { entry ->
                        SwipeToDelete(onDelete = {
                            viewModel.delete(entry)
                            scope.launch {
                                val r = snackbar.showSnackbar(deletedText, undoText, duration = SnackbarDuration.Short)
                                if (r == SnackbarResult.ActionPerformed) viewModel.undoDelete(entry)
                            }
                        }) {
                            EntryRow(entry, s.regions[entry.provinceCode]?.label()) { onOpenEntry(entry.id) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        onDismiss = { value -> if (value == SwipeToDismissBoxValue.EndToStart) onDelete() },
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(Chili).padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Icon(Icons.Default.Delete, contentDescription = t("Delete", "Șterge"), tint = Color.White) }
        },
    ) { content() }
}

@Composable
private fun EntryRow(entry: JournalEntry, provinceName: String?, onClick: () -> Unit) {
    Card(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.nameEn.ifBlank { entry.nameZh }, fontWeight = FontWeight.Bold, color = TextStrong)
                Text(entry.nameZh, fontSize = 13.sp, color = TextMuted)
                Text(
                    listOfNotNull(provinceName, DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.eatenAt)))
                        .joinToString(" · "),
                    fontSize = 12.sp, color = TextFaint,
                )
                if (entry.notes.isNotBlank()) Text(entry.notes, fontSize = 12.sp, color = TextStrong, maxLines = 2)
            }
            Row {
                repeat(5) { i ->
                    Icon(Icons.Default.Star, contentDescription = null, tint = if (i < entry.rating) Amber else Sage,
                        modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.width(2.dp))
        }
    }
}
