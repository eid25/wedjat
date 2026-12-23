package com.eid.wedjat.ui.skin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.engine.BackupManager
import com.eid.wedjat.ui.theme.Almarai
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.eid.wedjat.ui.a11y.a11yTap
import androidx.compose.foundation.layout.heightIn
import com.eid.wedjat.ui.a11y.A11yKey
import com.eid.wedjat.ui.a11y.LocalA11yStrings
import com.eid.wedjat.ui.a11y.a11yField



/**
 * Full backup and restore, password encrypted.
 *
 * The app is about to be reinstalled for the new signing key, and a reinstall
 * wipes the vault, bookmarks, reading list and history. This is the way back.
 */
@Composable
internal fun BackupPanel(palette: WedjatColors) {
    val en = false
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(BackupMode.None) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun say(text: String) {
        message = text
    }

    val create = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pass = password
        password = ""
        confirm = ""
        busy = true
        scope.launch {
            val bytes = runCatching { BackupManager.export(context, pass) }.getOrNull()
            val ok = if (bytes == null) false else runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("no stream")
                }
                true
            }.getOrDefault(false)
            busy = false
            say(
                if (ok) {
                    if (en) "Backup saved. Keep the password: without it the file cannot be opened."
                    else "النسخة اتحفظت. احتفظ بكلمة السر: من غيرها الملف مش هيتفتح."
                } else {
                    if (en) "Backup failed. Try another folder." else "النسخة فشلت. جرّب مكان تاني."
                },
            )
        }
    }

    val open = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pass = password
        password = ""
        confirm = ""
        busy = true
        scope.launch {
            val bytes = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }
            }.getOrNull()
            if (bytes == null) {
                busy = false
                say(if (en) "Could not read that file." else "مش قادر أقرا الملف ده.")
                return@launch
            }
            when (val outcome = BackupManager.import(context, pass, bytes)) {
                is BackupManager.Outcome.Ok -> {
                    val s = outcome.summary
                    say(
                        if (en) {
                            "Restored: ${s.prefs} settings, ${s.vault} passwords, ${s.files} engine files." +
                                if (s.needsRestart) " Close the app and open it again for history." else ""
                        } else {
                            "اترجع: ${s.prefs} إعداد، ${s.vault} باسورد، ${s.files} ملف محرك." +
                                if (s.needsRestart) " اقفل التطبيق وافتحه تاني عشان السجل." else ""
                        },
                    )
                }
                is BackupManager.Outcome.Failed -> say(
                    when (outcome.reason) {
                        BackupManager.Reason.BAD_PASSWORD ->
                            if (en) "Wrong password." else "كلمة السر غلط."
                        BackupManager.Reason.NOT_A_BACKUP ->
                            if (en) "That is not a Wedjat backup." else "ده مش ملف نسخة بتاع Wedjat."
                        BackupManager.Reason.IO ->
                            if (en) "Restore failed part way." else "الاسترجاع فشل في النص."
                    },
                )
            }
            busy = false
        }
    }

    val verify = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pass = password
        password = ""
        confirm = ""
        busy = true
        scope.launch {
            val bytes = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }
            }.getOrNull()
            if (bytes == null) {
                busy = false
                say(if (en) "Could not read that file." else "مش قادر أقرا الملف ده.")
                return@launch
            }
            when (val check = BackupManager.verify(pass, bytes)) {
                is BackupManager.Check.Ok -> {
                    val r = check.report
                    val inside = r.included.joinToString("، ")
                    val missing = r.skipped.joinToString("؛ ")
                    say(
                        if (en) {
                            "Backup is readable (schema ${r.schema}). Inside: ${r.prefs} settings files, " +
                                "${r.vault} passwords. Sections: $inside." +
                                (if (r.skipped.isNotEmpty()) " Skipped: $missing." else "") +
                                " Nothing on this phone was changed."
                        } else {
                            "النسخة سليمة (إصدار الصيغة ${r.schema}). جواها: ${r.prefs} ملف إعدادات، " +
                                "${r.vault} باسورد. الأقسام: $inside." +
                                (if (r.skipped.isNotEmpty()) " اللي اتخطى: $missing." else "") +
                                " مفيش أي حاجة على التليفون اتغيرت."
                        },
                    )
                }
                is BackupManager.Check.Failed -> say(
                    when (check.reason) {
                        BackupManager.Reason.BAD_PASSWORD ->
                            if (en) "Wrong password." else "كلمة السر غلط."
                        BackupManager.Reason.NOT_A_BACKUP ->
                            if (en) "That is not a Wedjat backup." else "ده مش ملف نسخة بتاع Wedjat."
                        BackupManager.Reason.IO ->
                            if (en) "Could not read the backup." else "مش قادر أقرا النسخة."
                    },
                )
            }
            busy = false
        }
    }

    if (mode != BackupMode.None) {
        val exporting = mode == BackupMode.Export
        AlertDialog(
            onDismissRequest = {
                if (!busy) {
                    mode = BackupMode.None
                    password = ""
                    confirm = ""
                }
            },
            title = {
                Text(
                    text = if (exporting) {
                        if (en) "Backup password" else "كلمة سر النسخة"
                    } else if (mode == BackupMode.Verify) {
                        if (en) "Check a backup" else "تحقق من النسخة"
                    } else {
                        if (en) "Restore" else "استرجاع"
                    },
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column {
                    Text(
                        text = if (exporting) {
                            if (en) {
                                "Everything is locked with this password. There is no copy of it anywhere: lose it and the file is gone."
                            } else {
                                "كل حاجة بتتقفل بكلمة السر دي. مفيش نسخة منها في أي مكان: لو ضاعت، الملف ضاع."
                            }
                        } else {
                            if (en) "The password you set when you made the backup." else "نفس كلمة السر اللي حطتها وقت النسخة."
                        },
                        fontFamily = Almarai,
                        fontSize = 13.sp,
                        color = palette.secondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    PasswordField(password, palette) { password = it }
                    if (exporting) {
                        Spacer(Modifier.height(8.dp))
                        PasswordField(confirm, palette) { confirm = it }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && password.length >= BackupManager.MIN_PASSWORD && (!exporting || password == confirm),
                    onClick = {
                        val go = mode
                        mode = BackupMode.None
                        when (go) {
                            BackupMode.Export -> create.launch(BackupManager.fileName())
                            BackupMode.Import -> open.launch(arrayOf("application/octet-stream", "*/*"))
                            else -> verify.launch(arrayOf("application/octet-stream", "*/*"))
                        }
                    },
                ) {
                    Text(
                        text = if (exporting) {
                            if (en) "Save" else "احفظ"
                        } else if (mode == BackupMode.Verify) {
                            if (en) "Check" else "اتحقق"
                        } else {
                            if (en) "Restore" else "استرجع"
                        },
                        fontFamily = Almarai,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        mode = BackupMode.None
                        password = ""
                        confirm = ""
                    },
                ) { Text(if (en) "Cancel" else "إلغاء", fontFamily = Almarai) }
            },
        )
    }

    Text(
        text = if (en) {
            "One encrypted file with settings, bookmarks, reading list, passwords, shortcuts and history. Make one before uninstalling the app."
        } else {
            "ملف واحد مشفّر فيه الإعدادات والإشارات وقائمة القراءة والباسوردات والاختصارات والسجل. اعمله قبل ما تشيل التطبيق."
        },
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 12.sp,
        modifier = Modifier.padding(bottom = 10.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BackupButton(
            label = if (busy) "..." else if (en) "Full backup" else "نسخة احتياطية كاملة",
            palette = palette,
        ) {
            if (!busy) {
                password = ""
                confirm = ""
                mode = BackupMode.Export
            }
        }
        BackupButton(
            label = if (en) "Restore" else "استرجاع",
            palette = palette,
        ) {
            if (!busy) {
                password = ""
                confirm = ""
                mode = BackupMode.Import
            }
        }
        BackupButton(
            label = if (en) "Check a backup" else "تحقق من النسخة",
            palette = palette,
        ) {
            if (!busy) {
                password = ""
                confirm = ""
                mode = BackupMode.Verify
            }
        }
    }
    message?.let {
        Text(
            text = it,
            color = palette.ink,
            fontFamily = Almarai,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun PasswordField(
    value: String,
    palette: WedjatColors,
    onChange: (String) -> Unit,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = palette.ink, fontFamily = Almarai, fontSize = 14.sp),
        cursorBrush = SolidColor(palette.ink),
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.fill, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .a11yField(LocalA11yStrings.current.get(A11yKey.BACKUP_PASSWORD)),
    )
}

@Composable
private fun BackupButton(label: String, palette: WedjatColors, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.fill)
            .a11yTap(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        Text(
            text = label,
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
    }
}

private enum class BackupMode { None, Export, Import, Verify }
