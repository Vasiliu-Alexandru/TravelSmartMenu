package com.example.travelsmartmenu.ui.journal

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.travelsmartmenu.ui.AppViewModelProvider
import com.example.travelsmartmenu.ui.common.label
import com.example.travelsmartmenu.ui.common.SectionLabel
import com.example.travelsmartmenu.ui.common.t
import com.example.travelsmartmenu.ui.theme.Amber
import com.example.travelsmartmenu.ui.theme.BorderLight
import com.example.travelsmartmenu.ui.theme.Chili
import com.example.travelsmartmenu.ui.theme.Cream
import com.example.travelsmartmenu.ui.theme.DarkGreen
import com.example.travelsmartmenu.ui.theme.Sage
import com.example.travelsmartmenu.ui.theme.TextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JournalEditScreen(
    onDone: () -> Unit,
    onSavedNew: () -> Unit,
    viewModel: JournalEditViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { viewModel.setPhoto(it) }

    LaunchedEffect(s.saved, s.deleted) {
        if (s.saved) { if (s.isNew) onSavedNew() else onDone() }
        if (s.deleted) onDone()
    }

    Scaffold(
        containerColor = Cream,
        topBar = {
            TopAppBar(
                title = {
                    Text(if (s.isNew) t("Add to journal", "Adaugă în jurnal") else t("Journal entry", "Intrare în jurnal"),
                        fontWeight = FontWeight.Bold, color = DarkGreen)
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("Back", "Înapoi"), tint = DarkGreen)
                    }
                },
                actions = {
                    if (!s.isNew) IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Default.Delete, contentDescription = t("Delete", "Șterge"), tint = Chili)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream),
            )
        },
    ) { padding ->
        if (s.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = DarkGreen) }
            return@Scaffold
        }
        val f = s.form
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
            focusedBorderColor = DarkGreen, unfocusedBorderColor = BorderLight,
        )
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = f.nameZh, onValueChange = { v -> viewModel.edit { it.copy(nameZh = v) } },
                label = { Text(t("Chinese name", "Nume chinezesc")) }, singleLine = true, colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = f.nameEn, onValueChange = { v -> viewModel.edit { it.copy(nameEn = v) } },
                label = { Text(t("What it is", "Ce este")) }, colors = fieldColors, modifier = Modifier.fillMaxWidth(),
            )

            if (s.variations.isNotEmpty()) {
                Column {
                    SectionLabel(t("Which version did you have?", "Ce variantă ai mâncat?"))
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        s.variations.distinctBy { it.regionCode }.forEach { v ->
                            FilterChip(
                                selected = f.variationRegion == v.regionCode,
                                onClick = { viewModel.edit { it.copy(variationRegion = if (it.variationRegion == v.regionCode) null else v.regionCode) } },
                                label = { Text(s.regions[v.regionCode]?.label() ?: v.regionCode) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Sage, selectedLabelColor = DarkGreen),
                            )
                        }
                    }
                }
            }

            Column {
                SectionLabel(t("Your rating", "Nota ta"))
                Row {
                    for (i in 1..5) {
                        IconButton(onClick = { viewModel.edit { it.copy(rating = i) } }) {
                            Icon(Icons.Default.Star, contentDescription = "$i", tint = if (i <= f.rating) Amber else Sage,
                                modifier = Modifier.size(36.dp))
                        }
                    }
                }
                Text(t("Ratings gently teach your taste profile.", "Notele îți ajustează ușor profilul de gust."),
                    fontSize = 12.sp, color = TextMuted)
            }

            OutlinedTextField(
                value = f.notes, onValueChange = { v -> viewModel.edit { it.copy(notes = v) } },
                label = { Text(t("Notes (restaurant, what to ask for…)", "Notițe (restaurant, ce să ceri…)")) },
                minLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel(t("Where", "Unde"))
                val where = listOfNotNull(
                    f.provinceCode?.let { s.regions[it]?.label() },
                    if (f.latitude != null && f.longitude != null) "%.4f, %.4f".format(f.latitude, f.longitude) else null,
                ).joinToString(" · ").ifBlank { t("No location", "Fără locație") }
                Text(where, color = DarkGreen, fontWeight = FontWeight.SemiBold)
                when (s.locationMessage) {
                    "permission" -> Text(t("Location permission is off.", "Permisiunea de locație e oprită."), fontSize = 12.sp, color = Amber)
                    "unavailable" -> Text(t("No GPS fix right now.", "Fără semnal GPS acum."), fontSize = 12.sp, color = Amber)
                }
                OutlinedButton(onClick = { viewModel.useCurrentLocation(fresh = true) }, enabled = !s.locating) {
                    if (s.locating) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = DarkGreen)
                    else Icon(Icons.Default.MyLocation, contentDescription = null, tint = DarkGreen)
                    Spacer(Modifier.width(8.dp))
                    Text(t("Use my current location", "Folosește locația curentă"), color = DarkGreen)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel(t("Photo", "Poză"))
                f.photoUri?.let { PhotoPreview(Uri.parse(it)) }
                Row {
                    OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = DarkGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(if (f.photoUri == null) t("Add photo", "Adaugă poză") else t("Change photo", "Schimbă poza"), color = DarkGreen)
                    }
                    if (f.photoUri != null) TextButton(onClick = { viewModel.setPhoto(null) }) {
                        Text(t("Remove", "Elimină"), color = Chili)
                    }
                }
            }

            Button(
                onClick = viewModel::save,
                enabled = s.canSave,
                colors = ButtonDefaults.buttonColors(containerColor = DarkGreen),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(if (s.isNew) t("Save to journal", "Salvează în jurnal") else t("Save changes", "Salvează modificările"), fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(t("Delete this entry?", "Ștergi această intrare?")) },
        text = { Text(t("It will be removed from your journal and map.", "Va fi eliminată din jurnal și de pe hartă.")) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; viewModel.delete() }) { Text(t("Delete", "Șterge"), color = Chili) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(t("Cancel", "Anulează")) } },
    )
}

@Composable
private fun PhotoPreview(uri: Uri) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) { runCatching { decodeSampled(context, uri, 1024) }.getOrNull() }
    }
    bitmap?.let {
        Image(
            it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)).clickable { },
        )
    }
}

private fun decodeSampled(context: android.content.Context, uri: Uri, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}
