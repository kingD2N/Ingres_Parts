/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.text.Normalizer
import java.util.Locale
import org.ingres.parts.R

/** Satu hasil pencarian fitur: judul, kelompoknya, dan aksi membuka. */
internal class SearchHit(val title: String, val where: String, val open: () -> Unit)

/**
 * Cocok bila semua kata pencarian ada di [text] (huruf besar/kecil dan aksen diabaikan),
 * mis. "cas batas" cocok dengan "Batas cas kustom".
 */
internal fun searchMatches(query: String, text: String): Boolean {
    val words = fold(query).split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return false
    val hay = fold(text)
    return words.all { hay.contains(it) }
}

private fun fold(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

/** Kolom cari fitur di halaman utama. */
@Composable
internal fun FeatureSearchField(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().glassPanel(RoundedCornerShape(28.dp)),
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        placeholder = { Text(stringResource(R.string.feature_search_hint)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.search_clear))
                }
            }
        },
    )
}

/** Daftar hasil pencarian; kosong = pesan tidak ditemukan. */
@Composable
internal fun FeatureSearchResults(hits: List<SearchHit>) {
    Section(stringResource(R.string.search_results)) {
        if (hits.isEmpty()) {
            Text(
                stringResource(R.string.search_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            )
        } else {
            for (h in hits) ClickRow(h.title, h.where, h.open)
        }
    }
}
