package com.tugas_akhir.penguaduanapp.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Pilihan nomor RW/RT dua digit ("01"–"12"). */
@Composable
fun PilihNomor(
    label: String,
    nilai: String?,
    pilihan: List<String>,
    onPilih: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var buka by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { buka = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(if (nilai == null) "Pilih $label" else "$label $nilai", modifier = Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = buka, onDismissRequest = { buka = false }) {
            pilihan.forEach { n ->
                DropdownMenuItem(text = { Text("$label $n") }, onClick = { onPilih(n); buka = false })
            }
        }
    }
}
