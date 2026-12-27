/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemProperties
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import org.ingres.parts.R

private const val URL_SOURCE = "https://github.com/kingD2N/Ingres_Parts"
private const val URL_AUTHOR = "https://github.com/kingD2N"
private const val URL_GROUP = "https://t.me/IngresF4gtindo"
private const val URL_DONATE = "https://kingd2n.github.io/ALL-PROJECT-D2N/donasi/"

/** versionName dari AndroidManifest.xml (tanggal pembaruan). */
internal fun partsVersion(ctx: Context): String =
    try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "-"
    } catch (e: Exception) {
        "-"
    }

/** Baris info HP dan ROM: judul dan isi. Tanpa nomor seri, IMEI, atau akun. */
private fun deviceInfo(ctx: Context): List<Pair<String, String>> {
    val name =
        Settings.Global.getString(ctx.contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() }
            ?: SystemProperties.get("ro.product.marketname").takeIf { it.isNotBlank() }
            ?: Build.MODEL
    return listOf(
        ctx.getString(R.string.about_model) to "$name (${Build.DEVICE})",
        ctx.getString(R.string.about_rom) to Build.DISPLAY,
        ctx.getString(R.string.about_android) to
            ctx.getString(R.string.about_android_value, Build.VERSION.RELEASE, Build.VERSION.SECURITY_PATCH),
        ctx.getString(R.string.about_build) to DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(Build.TIME)),
        ctx.getString(R.string.about_kernel) to (System.getProperty("os.version") ?: "-"),
    )
}

/** Tentang Ingres Parts: versi, yang baru, info HP dan ROM, tautan, lisensi. */
@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember { partsVersion(context) }
    val info = remember { deviceInfo(context) }

    fun open(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(context, R.string.about_no_browser, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.about_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { AboutHero(version) }
            item {
                Section(stringResource(R.string.about_news)) {
                    val news =
                        listOf(
                            R.string.about_news_10, R.string.about_news_9, R.string.about_news_8,
                            R.string.about_news_7, R.string.about_news_6, R.string.about_news_1, R.string.about_news_2,
                            R.string.about_news_3, R.string.about_news_4, R.string.about_news_5,
                        )
                    Column(
                        Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (n in news) {
                            Row {
                                Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Text(stringResource(n), style = MaterialTheme.typography.bodyMedium, color = titleColor())
                            }
                        }
                    }
                    ClickRow(stringResource(R.string.about_changes), stringResource(R.string.about_changes_desc)) {
                        open("$URL_SOURCE/commits/main")
                    }
                }
            }
            item {
                Section(stringResource(R.string.about_device)) {
                    Column(
                        Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for ((title, value) in info) TitleDesc(title, value, Modifier)
                    }
                    ClickRow(stringResource(R.string.about_copy), stringResource(R.string.about_copy_desc)) {
                        val text = (listOf("Ingres Parts" to version) + info).joinToString("\n") { it.first + ": " + it.second }
                        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Ingres Parts", text))
                        Toast.makeText(context, R.string.about_copied, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            item {
                Section(stringResource(R.string.about_links)) {
                    ClickRow(stringResource(R.string.about_group), stringResource(R.string.about_group_desc)) { open(URL_GROUP) }
                    ClickRow(stringResource(R.string.about_source), "github.com/kingD2N/Ingres_Parts") { open(URL_SOURCE) }
                    ClickRow(stringResource(R.string.about_author), "github.com/kingD2N") { open(URL_AUTHOR) }
                    ClickRow(stringResource(R.string.about_issue), stringResource(R.string.about_issue_desc)) { open("$URL_SOURCE/issues") }
                    ClickRow(stringResource(R.string.about_donate), stringResource(R.string.about_donate_desc)) { open(URL_DONATE) }
                }
            }
            item {
                Section(stringResource(R.string.about_license)) {
                    ClickRow(stringResource(R.string.about_license_own), stringResource(R.string.about_license_own_desc)) {
                        open("$URL_SOURCE/blob/main/LICENSE")
                    }
                    Column(
                        Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TitleDesc(stringResource(R.string.about_thanks_rr), stringResource(R.string.about_thanks_rr_desc), Modifier)
                        TitleDesc(stringResource(R.string.about_thanks_icons), stringResource(R.string.about_thanks_icons_desc), Modifier)
                    }
                }
            }
        }
    }
}

/** Kartu atas: ikon, nama, versi, dan pembuat. */
@Composable
private fun AboutHero(version: String) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth()
            .cardPanel(RoundedCornerShape(26.dp), scheme.surface, scheme.primary.copy(alpha = 0.35f))
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(84.dp).background(scheme.primary, CircleShape), Alignment.Center) {
            Icon(
                painterResource(R.drawable.ic_stat_parts),
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(48.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = titleColor(),
        )
        Text(stringResource(R.string.about_version, version), style = MaterialTheme.typography.bodyLarge, color = scheme.primary)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = bodyColor(),
            textAlign = TextAlign.Center,
        )
        Text(stringResource(R.string.about_by), style = MaterialTheme.typography.bodyMedium, color = bodyColor(), textAlign = TextAlign.Center)
    }
}
