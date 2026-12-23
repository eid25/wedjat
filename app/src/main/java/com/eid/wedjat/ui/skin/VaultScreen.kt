package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.VaultRow
import com.eid.wedjat.ui.model.VaultUi
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.a11y.a11yTap
import com.eid.wedjat.ui.a11y.A11yKey
import com.eid.wedjat.ui.a11y.LocalA11yStrings
import com.eid.wedjat.ui.a11y.a11yField



/**
 * The password vault: a list, a search field, an add form, and the two buttons
 * that get data in and out. Same visual language as the rest of the browser.
 */
@Composable
internal fun VaultScreen(
    state: VaultUi,
    actions: BrowserActions,
    palette: WedjatColors,
    lang: UiLang,
) {
    val en = lang == UiLang.EN
    var adding by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var confirmExport by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.fill)
                    .a11yTap(label = LocalA11yStrings.current.get(A11yKey.VAULT_CLOSE)) { actions.closeVault() },
                contentAlignment = Alignment.Center,
            ) {
                BackGlyph(palette.ink, 20.dp)
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = if (en) "Passwords" else "الباسوردات",
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 28.sp,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Field(
                value = state.query,
                hint = if (en) "Search" else "دوّر",
                palette = palette,
                onChange = { actions.vaultSearch(it) },
            )
            Spacer(Modifier.height(10.dp))

            if (state.error != null) {
                Note(state.error, palette, 0xFFD9534F.toInt())
                Spacer(Modifier.height(8.dp))
            }
            if (state.message != null) {
                Note(state.message, palette, 0xFF2E9E6B.toInt())
                Spacer(Modifier.height(8.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallPill(if (en) "Add" else "أضف", palette) { adding = !adding }
                SmallPill(if (en) "Export" else "صدّر", palette) { confirmExport = true }
                SmallPill(if (en) "Import" else "استورد", palette) { actions.vaultImport() }
            }
            Spacer(Modifier.height(10.dp))

            // The warning comes before the file picker opens, not after the file is
            // already written: at that point the export has already happened.
            if (confirmExport) {
                Note(
                    if (en) {
                        "The export file holds your passwords as readable text. Anyone who " +
                            "gets the file can read them. Save it somewhere safe and delete it " +
                            "when you're done."
                    } else {
                        "ملف التصدير فيه باسورداتك كنص مقروء. أي حد يوصل للملف يقدر يقراها. " +
                            "احفظه في مكان آمن وامسحه بعد ما تخلص."
                    },
                    palette,
                    0xFFD9534F.toInt(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallPill(if (en) "Choose file…" else "اختار الملف…", palette) {
                        confirmExport = false
                        actions.vaultExport()
                    }
                    SmallPill(if (en) "Cancel" else "إلغاء", palette) { confirmExport = false }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (adding) {
                Field(title, if (en) "Site name" else "اسم الموقع", palette) { title = it }
                Field(url, if (en) "Address (https://…)" else "العنوان (https://…)", palette) { url = it }
                Field(username, if (en) "Username" else "اسم المستخدم", palette) { username = it }
                Field(
                    value = password,
                    hint = if (en) "Password" else "الباسورد",
                    palette = palette,
                    secret = true,
                ) { password = it }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallPill(if (en) "Generate" else "ولّد", palette) {
                        password = actions.vaultGenerate()
                    }
                    SmallPill(if (en) "Save" else "احفظ", palette) {
                        actions.vaultSave(title, url, username, password)
                        title = ""
                        url = ""
                        username = ""
                        password = ""
                        adding = false
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            if (state.rows.isEmpty()) {
                Text(
                    text = if (en) "Nothing saved yet." else "مفيش حاجة محفوظة لسه.",
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }

            state.rows.forEach { row ->
                EntryRow(row, palette, en, onFill = { actions.vaultFill(row.id) }, onDelete = {
                    actions.vaultDelete(row.id)
                })
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun EntryRow(
    row: VaultRow,
    palette: WedjatColors,
    en: Boolean,
    onFill: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.fill)
            .a11yTap(onClick = onFill)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = row.title.ifBlank { row.host },
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = row.username.ifBlank { row.host },
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = if (en) "Delete" else "امسح",
            color = palette.secondary,
            fontFamily = Almarai,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .a11yTap(onClick = onDelete, label = LocalA11yStrings.current.get(A11yKey.VAULT_DELETE, label))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun Field(
    value: String,
    hint: String,
    palette: WedjatColors,
    secret: Boolean = false,
    onChange: (String) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.fill)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) {
            Text(hint, color = palette.secondary, fontFamily = Almarai, fontSize = 14.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                textDirection = TextDirection.Ltr,
            ),
            cursorBrush = SolidColor(palette.lapiz),
            visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text,
            ),
            modifier = Modifier.fillMaxWidth().a11yField(hint),
        )
    }
}

@Composable
private fun SmallPill(label: String, palette: WedjatColors, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.fill)
            .a11yTap(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, color = palette.ink, fontFamily = Almarai, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun Note(text: String, palette: WedjatColors, tint: Int) {
    Text(
        text = text,
        color = androidx.compose.ui.graphics.Color(tint),
        fontFamily = Almarai,
        fontSize = 13.sp,
    )
}
