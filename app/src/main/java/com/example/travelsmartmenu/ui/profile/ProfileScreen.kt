package com.example.travelsmartmenu.ui.profile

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.travelsmartmenu.data.prefs.UserSettings
import com.example.travelsmartmenu.domain.Allergen
import com.example.travelsmartmenu.domain.DietRule
import com.example.travelsmartmenu.domain.Flavour
import com.example.travelsmartmenu.ui.AppViewModelProvider
import com.example.travelsmartmenu.ui.common.Card
import com.example.travelsmartmenu.ui.common.LocationBar
import com.example.travelsmartmenu.ui.common.SectionLabel
import com.example.travelsmartmenu.ui.common.label
import com.example.travelsmartmenu.ui.common.t
import com.example.travelsmartmenu.ui.theme.Chili
import com.example.travelsmartmenu.ui.theme.DarkGreen
import com.example.travelsmartmenu.ui.theme.Sage
import com.example.travelsmartmenu.ui.theme.TextFaint
import com.example.travelsmartmenu.ui.theme.TextMuted
import com.example.travelsmartmenu.ui.theme.TextStrong
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    onShowIntro: () -> Unit,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val taste = s.taste

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(t("Your taste", "Gustul tău"), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = DarkGreen)
        Text(
            t("Recommendations compare each dish's flavours with these. Journal ratings fine-tune them over time.",
                "Recomandările compară gustul fiecărui preparat cu acestea. Notele din jurnal le ajustează în timp."),
            fontSize = 13.sp, color = TextMuted,
        )

        Card {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel(t("Flavours", "Gusturi"))
                for (f in Flavour.entries) LikeSlider(f, taste.like(f)) { viewModel.setLike(f, it) }
            }
        }

        Card {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel(t("Limits", "Limite"))
                LimitSlider(t("辣 Most spicy I enjoy", "辣 Cel mai picant care îmi place"), taste.spiceLimit, viewModel::setSpiceLimit)
                LimitSlider(t("麻 Most numbing I enjoy", "麻 Cel mai amorțitor care îmi place"), taste.numbingLimit, viewModel::setNumbingLimit)
                Text(t("Dishes above a limit lose points quickly.", "Preparatele peste limită pierd rapid puncte."),
                    fontSize = 12.sp, color = TextFaint)
            }
        }

        Card {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(t("Allergies", "Alergii"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (a in Allergen.entries) Chip(a.label(), a in taste.allergens, warn = true) { viewModel.toggleAllergen(a) }
                }
                SectionLabel(t("Diet", "Dietă"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (d in DietRule.entries) Chip(d.label(), d in taste.dietRules) { viewModel.toggleDiet(d) }
                }
                Text(t("Dishes that usually contain these are never recommended and are marked with a warning.",
                    "Preparatele care de obicei le conțin nu sunt recomandate și sunt marcate cu un avertisment."),
                    fontSize = 12.sp, color = TextFaint)
            }
        }

        Card {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel(t("Location and language", "Locație și limbă"))
                LocationBar(
                    s.location, s.settings.manualProvince, s.regions.associateBy { it.code },
                    modifier = Modifier.clickable { viewModel.refreshLocation() },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Tailor dishes to the province I'm in", "Adaptează preparatele la provincia mea"),
                        fontSize = 14.sp, color = TextStrong, modifier = Modifier.weight(1f))
                    Switch(
                        checked = s.settings.tailorToProvince, onCheckedChange = { viewModel.setTailor(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = DarkGreen),
                    )
                }
                ProvincePicker(s.settings.manualProvince, s.regions.map { it.code to "${it.nameEn} ${it.nameZh}" }) {
                    viewModel.setManualProvince(it)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (lang in listOf(UserSettings.ENGLISH, UserSettings.ROMANIAN)) {
                        Chip(lang, s.settings.language == lang) { viewModel.setLanguage(lang) }
                    }
                }
                TextButton(onClick = onShowIntro) { Text(t("Show the welcome page again", "Arată din nou pagina de start"), color = DarkGreen) }
            }
        }

        Text(
            t("Offline data: 3,102 dish names from the official Beijing menu translation list, hand-written dish guides, " +
                "province outlines from Natural Earth (public domain), traditional→simplified table from OpenCC (Apache-2.0).",
                "Date offline: 3.102 nume de preparate din lista oficială de traduceri a meniurilor din Beijing, ghiduri scrise de mână, " +
                    "contururi de provincii din Natural Earth (domeniu public), tabel tradițional→simplificat din OpenCC (Apache-2.0)."),
            fontSize = 11.sp, color = TextFaint,
        )
        Spacer(Modifier.height(8.dp))
    }
}

private val LIKE_LABELS_EN = listOf("Avoid", "Dislike", "Neutral", "Like", "Love")
private val LIKE_LABELS_RO = listOf("Evit", "Nu-mi place", "Neutru", "Îmi place", "Ador")

@Composable
private fun LikeSlider(flavour: Flavour, value: Float, onChange: (Float) -> Unit) {
    // Local state while dragging; saved when the finger lifts.
    var dragging by remember(value) { mutableFloatStateOf(value) }
    val labels = if (com.example.travelsmartmenu.ui.common.LocalRomanian.current) LIKE_LABELS_RO else LIKE_LABELS_EN
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${flavour.zh} ${flavour.label()}", fontSize = 13.sp, color = TextStrong, modifier = Modifier.width(140.dp))
        Slider(
            value = dragging, onValueChange = { dragging = it }, onValueChangeFinished = { onChange(dragging.roundToInt().toFloat()) },
            valueRange = -2f..2f, steps = 3,
            colors = SliderDefaults.colors(thumbColor = DarkGreen, activeTrackColor = DarkGreen, inactiveTrackColor = Sage),
            modifier = Modifier.weight(1f),
        )
        Text(labels[(dragging.roundToInt() + 2).coerceIn(0, 4)], fontSize = 12.sp, color = TextMuted, modifier = Modifier.width(72.dp).padding(start = 6.dp))
    }
}

@Composable
private fun LimitSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    var dragging by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Text("$label: ${dragging.roundToInt()}/5", fontSize = 13.sp, color = TextStrong)
    Slider(
        value = dragging, onValueChange = { dragging = it }, onValueChangeFinished = { onChange(dragging.roundToInt()) },
        valueRange = 0f..5f, steps = 4,
        colors = SliderDefaults.colors(thumbColor = Chili, activeTrackColor = Chili, inactiveTrackColor = Sage),
    )
}

@Composable
private fun Chip(label: String, selected: Boolean, warn: Boolean = false, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label, fontSize = 12.sp) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = if (warn) Chili else Sage,
            selectedLabelColor = if (warn) androidx.compose.ui.graphics.Color.White else DarkGreen,
        ),
    )
}

@Composable
private fun ProvincePicker(selected: String?, options: List<Pair<String, String>>, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().clickable { open = true }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t("Province when GPS is off", "Provincia când GPS-ul e oprit"), fontSize = 14.sp, color = TextStrong)
                Text(options.firstOrNull { it.first == selected }?.second ?: t("Not set", "Nesetat"), fontSize = 13.sp, color = DarkGreen)
            }
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = TextMuted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(t("Not set", "Nesetat")) }, onClick = { onPick(null); open = false })
            for ((code, name) in options) DropdownMenuItem(text = { Text(name) }, onClick = { onPick(code); open = false })
        }
    }
}
