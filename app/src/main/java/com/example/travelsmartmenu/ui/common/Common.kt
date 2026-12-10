package com.example.travelsmartmenu.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.EggAlt
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RamenDining
import androidx.compose.material.icons.filled.RiceBowl
import androidx.compose.material.icons.filled.SetMeal
import androidx.compose.material.icons.filled.SoupKitchen
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.OutdoorGrill
import androidx.compose.material.icons.filled.Icecream
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.travelsmartmenu.data.LocationState
import com.example.travelsmartmenu.data.Region
import com.example.travelsmartmenu.domain.Allergen
import com.example.travelsmartmenu.domain.DietRule
import com.example.travelsmartmenu.domain.DishCategory
import com.example.travelsmartmenu.domain.Flavour
import com.example.travelsmartmenu.domain.FlavourProfile
import com.example.travelsmartmenu.domain.MatchType
import com.example.travelsmartmenu.domain.Reason
import com.example.travelsmartmenu.domain.Recommendation
import com.example.travelsmartmenu.ui.theme.Amber
import com.example.travelsmartmenu.ui.theme.BorderLight
import com.example.travelsmartmenu.ui.theme.Chili
import com.example.travelsmartmenu.ui.theme.DarkGreen
import com.example.travelsmartmenu.ui.theme.Sage
import com.example.travelsmartmenu.ui.theme.ScoreHigh
import com.example.travelsmartmenu.ui.theme.ScoreLow
import com.example.travelsmartmenu.ui.theme.ScoreMid
import com.example.travelsmartmenu.ui.theme.TextFaint
import com.example.travelsmartmenu.ui.theme.TextMuted
import com.example.travelsmartmenu.ui.theme.TextStrong
import com.example.travelsmartmenu.ui.theme.WarningBg

// ------------------------------------------------------------------ language

/** True when the UI language is Romanian. Dish content itself is in English. */
val LocalRomanian = compositionLocalOf { false }

/** Picks the English or Romanian text for the current language. */
@Composable
fun t(en: String, ro: String): String = if (LocalRomanian.current) ro else en

@Composable fun Flavour.label() = t(en, ro)
@Composable fun Allergen.label() = t(en, ro)
@Composable fun DietRule.label() = t(en, ro)
@Composable fun DishCategory.label() = t(en, ro)

/** Province names; most are the same in Romanian. */
private val REGION_RO = mapOf(
    "NM" to "Mongolia Interioară", "XZ" to "Tibet (Xizang)", "MO" to "Macao",
)

fun com.example.travelsmartmenu.data.Region.name(romanian: Boolean): String =
    if (romanian) REGION_RO[code] ?: nameEn else nameEn

@Composable fun com.example.travelsmartmenu.data.Region.label(): String = name(LocalRomanian.current)

// Dish text in the chosen language (English when no Romanian text exists).
@Composable fun com.example.travelsmartmenu.data.Dish.displayName() = t(nameEn, ro?.name ?: nameEn)
@Composable fun com.example.travelsmartmenu.domain.NamePart.displayMeaning() = t(meaning, meaningRo ?: meaning)
@Composable fun com.example.travelsmartmenu.domain.Breakdown.displaySummary() = t(summary, summaryRo)

/** "spicier, less numbing" for the flavour changes of a regional version. */
@Composable
fun flavourChangesText(changes: List<Pair<Flavour, Int>>): String {
    val romanian = LocalRomanian.current
    return changes.joinToString(", ") { (f, d) ->
        when {
            romanian && d > 0 -> "mai ${f.ro.lowercase()}"
            romanian -> "mai puțin ${f.ro.lowercase()}"
            d > 0 -> "more ${f.en.lowercase()}"
            else -> "less ${f.en.lowercase()}"
        }
    }
}

// ------------------------------------------------------------------ small building blocks

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = TextMuted,
        modifier = modifier,
    )
}

@Composable
fun Card(modifier: Modifier = Modifier, color: Color = Color.White, content: @Composable () -> Unit) {
    Surface(
        color = color,
        shape = RoundedCornerShape(14.dp),
        border = if (color == Color.White) androidx.compose.foundation.BorderStroke(1.dp, BorderLight) else null,
        modifier = modifier.fillMaxWidth(),
    ) { content() }
}

fun scoreColor(score: Int): Color = when {
    score >= 70 -> ScoreHigh
    score >= 45 -> ScoreMid
    else -> ScoreLow
}

/** Round badge with the 0..100 recommendation score ("?" when unknown, a warning when blocked). */
@Composable
fun ScoreBadge(recommendation: Recommendation?, size: Int = 46) {
    val score = recommendation?.score
    val blocked = recommendation?.blocked == true
    val color = when {
        blocked -> Chili
        score == null -> TextFaint
        else -> scoreColor(score)
    }
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.12f))
            .border(2.dp, color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (blocked) {
            Icon(Icons.Default.Warning, contentDescription = t("Not suitable", "Nepotrivit"), tint = color,
                modifier = Modifier.size((size / 2).dp))
        } else {
            Text(
                text = score?.toString() ?: "?",
                color = color,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size / 2.6).sp,
            )
        }
    }
}

/** One-line explanation of a score, e.g. "You love sour · spicier than your limit". */
@Composable
fun reasonText(reason: Reason): String = when (reason) {
    is Reason.Likes -> if (reason.love) t("you love ${reason.flavour.en.lowercase()}", "îți place mult ${reason.flavour.ro.lowercase()}")
    else t("you like ${reason.flavour.en.lowercase()}", "îți place ${reason.flavour.ro.lowercase()}")
    is Reason.Dislikes -> t("${reason.flavour.en.lowercase()}, which you avoid", "${reason.flavour.ro.lowercase()}, pe care îl eviți")
    is Reason.OverLimit -> t(
        "${reason.flavour.en.lowercase()} ${reason.level}/5, above your limit of ${reason.limit}",
        "${reason.flavour.ro.lowercase()} ${reason.level}/5, peste limita ta de ${reason.limit}",
    )
    Reason.Uncertain -> t("estimated from the name", "estimat din nume")
}

@Composable
fun ReasonsLine(recommendation: Recommendation, max: Int = 2) {
    val parts = recommendation.reasons.take(max).map { reasonText(it) }
    if (parts.isNotEmpty()) {
        Text(
            text = parts.joinToString(" · ").replaceFirstChar { it.uppercase() },
            fontSize = 12.sp,
            color = TextMuted,
        )
    }
}

/** Red box listing what the dish usually contains that the user must avoid. */
@Composable
fun WarningBox(recommendation: Recommendation, modifier: Modifier = Modifier) {
    if (!recommendation.blocked && !recommendation.vegetarianUnconfirmed) return
    val romanian = LocalRomanian.current
    val lines = buildList {
        if (recommendation.allergenHits.isNotEmpty()) add(
            t("Usually contains: ", "De obicei conține: ") +
                recommendation.allergenHits.joinToString(", ") { (if (romanian) it.ro else it.en).lowercase() }
        )
        for (rule in recommendation.dietHits) add(
            when (rule) {
                DietRule.VEGETARIAN -> t("Not vegetarian", "Nu e vegetarian")
                DietRule.NO_PORK -> t("Contains pork", "Conține porc")
                DietRule.NO_BEEF -> t("Contains beef", "Conține vită")
                DietRule.NO_SEAFOOD -> t("Contains fish or seafood", "Conține pește sau fructe de mare")
            }
        )
        if (recommendation.vegetarianUnconfirmed && recommendation.dietHits.isEmpty()) add(
            t("Vegetarian not confirmed: ask staff (lard or meat stock is common)",
                "Vegetarian neconfirmat: întreabă personalul (untura sau supa de carne sunt frecvente)")
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(WarningBg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = Chili, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(lines.joinToString("\n"), fontSize = 12.sp, color = Chili, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlavourChips(flavours: FlavourProfile, max: Int = 3) {
    val dominant = flavours.dominant(max)
    if (dominant.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (f in dominant) {
            val hot = f == Flavour.SPICY || f == Flavour.NUMBING
            Text(
                text = "${f.zh} ${f.label()}",
                fontSize = 11.sp,
                color = if (hot) Chili else DarkGreen,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (hot) WarningBg else Sage)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

/** Horizontal bars, one per flavour with a value, as a compact flavour chart. */
@Composable
fun FlavourBars(flavours: FlavourProfile, compareTo: FlavourProfile? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (f in Flavour.entries) {
            val v = flavours[f]
            val other = compareTo?.get(f) ?: 0
            if (v == 0 && other == 0) continue
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${f.zh} ${f.label()}", fontSize = 12.sp, color = TextStrong, modifier = Modifier.width(150.dp))
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (i in 1..5) {
                        val hot = f == Flavour.SPICY || f == Flavour.NUMBING
                        Box(
                            Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    when {
                                        i <= v -> if (hot) Chili else DarkGreen
                                        else -> Sage
                                    }
                                )
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text("$v", fontSize = 12.sp, color = TextMuted, modifier = Modifier.width(14.dp))
            }
        }
    }
}

fun categoryIcon(category: DishCategory?): ImageVector = when (category) {
    DishCategory.NOODLES -> Icons.Default.RamenDining
    DishCategory.RICE -> Icons.Default.RiceBowl
    DishCategory.SOUP, DishCategory.HOTPOT -> Icons.Default.SoupKitchen
    DishCategory.SEAFOOD -> Icons.Default.SetMeal
    DishCategory.VEGETABLE, DishCategory.TOFU -> Icons.Default.Spa
    DishCategory.DUMPLINGS -> Icons.Default.LunchDining
    DishCategory.BREAD -> Icons.Default.BakeryDining
    DishCategory.BBQ -> Icons.Default.OutdoorGrill
    DishCategory.DESSERT -> Icons.Default.Icecream
    DishCategory.DRINK -> Icons.Default.LocalBar
    DishCategory.SNACK, DishCategory.WESTERN -> Icons.Default.Fastfood
    DishCategory.COLD -> Icons.Default.Restaurant
    DishCategory.POULTRY -> Icons.Default.EggAlt
    DishCategory.MEAT -> Icons.Default.LocalFireDepartment
    null -> Icons.Default.Restaurant
}

@Composable
fun CategoryIcon(category: DishCategory?, size: Int = 40) {
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Sage),
        contentAlignment = Alignment.Center,
    ) {
        Icon(categoryIcon(category), contentDescription = category?.label(), tint = DarkGreen,
            modifier = Modifier.size((size * 0.55).dp))
    }
}

@Composable
fun matchLabel(type: MatchType): String = when (type) {
    MatchType.EXACT -> t("Known dish", "Preparat cunoscut")
    MatchType.CONTAINS -> t("Known dish + extras", "Preparat cunoscut + extra")
    MatchType.CLOSE -> t("Similar name (check)", "Nume similar (verifică)")
    MatchType.BREAKDOWN -> t("Explained from the name", "Explicat din nume")
    MatchType.UNKNOWN -> t("Not recognised", "Nerecunoscut")
}

/** The GPS bar: "📍 Sichuan · 30.66°N 104.06°E". */
@Composable
fun LocationBar(
    state: LocationState,
    manualProvince: String?,
    regions: Map<String, Region>,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
) {
    val fg = if (dark) Color.White else DarkGreen
    val text = when (state) {
        is LocationState.Found -> {
            val province = state.provinceCode?.let { regions[it]?.label() } ?: t("Outside China", "În afara Chinei")
            val coords = "%.2f°%s %.2f°%s".format(
                kotlin.math.abs(state.latitude), if (state.latitude >= 0) "N" else "S",
                kotlin.math.abs(state.longitude), if (state.longitude >= 0) "E" else "W",
            )
            "$province · $coords"
        }
        LocationState.Searching -> t("Finding your location…", "Se caută locația…")
        LocationState.NoPermission -> t("Location off", "Locație oprită")
        LocationState.Unavailable -> t("No GPS signal", "Fără semnal GPS")
        LocationState.Unknown -> t("Location", "Locație")
    }
    val manual = manualProvince?.let { regions[it]?.label() }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (dark) Color.Black.copy(alpha = 0.55f) else Sage)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Place, contentDescription = null, tint = if (state is LocationState.Found) Chili else fg,
            modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (state !is LocationState.Found && manual != null) "$manual (${t("chosen", "ales")})" else text,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** The province to tailor dish info to: GPS first, else the one the user picked. */
fun effectiveProvince(state: LocationState, manualProvince: String?): String? =
    (state as? LocationState.Found)?.provinceCode ?: manualProvince

@Composable
fun AmberNote(text: String) {
    Text(text, fontSize = 12.sp, color = Amber)
}
