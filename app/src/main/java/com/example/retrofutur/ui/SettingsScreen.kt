package com.example.retrofutur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retrofutur.lifequest.LifeQuestSettings
import com.example.retrofutur.lifequest.Pairing
import com.example.retrofutur.ui.theme.Laiton

const val SERVER_FIELD_TAG = "settings_server"
const val TOKEN_FIELD_TAG = "settings_token"

/**
 * Settings of the launcher. A pairing link ([prefill] or the clipboard) only fills the fields:
 * nothing is kept before "Vérifier et relier".
 */
@Composable
fun SettingsScreen(
    settings: LifeQuestSettings,
    prefill: Pairing?,
    readClipboard: () -> String,
    onConnect: (server: String, token: String, onResult: (String?) -> Unit) -> Unit,
    onDisconnect: () -> Unit,
    onLockWallpaper: (Boolean) -> Unit,
    onHideLockTitle: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    // Plain remember: the token must not be written to the saved instance state
    var server by remember(prefill, settings.server) { mutableStateOf(prefill?.server ?: settings.server) }
    var token by remember(prefill) { mutableStateOf(prefill?.token ?: "") }
    var status by remember(prefill) {
        mutableStateOf(prefill?.let { "Lien reçu. Vérifie l'adresse puis touche « Vérifier et relier »." })
    }
    var busy by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Laiton.Ink)
            .pointerInput(Unit) {}
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("réglages", color = Laiton.Brass, fontFamily = Laiton.Pixel, fontSize = 24.sp)
        Spacer(Modifier.height(16.dp))
        Text("LifeQuest", color = Laiton.Brass, fontFamily = Laiton.Pixel, fontSize = 18.sp)
        Spacer(Modifier.height(4.dp))
        PaneNote(if (settings.configured) "Relié à ${settings.server}" else "Pas encore relié.")

        Field("Adresse du serveur", server, SERVER_FIELD_TAG, KeyboardType.Uri, VisualTransformation.None) { server = it }
        Field("Jeton du téléphone", token, TOKEN_FIELD_TAG, KeyboardType.Password, PasswordVisualTransformation()) { token = it }

        PaneLink("Coller le lien de jumelage", {
            val pairing = Pairing.parse(readClipboard())
            if (pairing == null) {
                status = "Pas de lien de jumelage dans le presse-papiers."
            } else {
                server = pairing.server
                token = pairing.token
                status = "Lien collé. Touche « Vérifier et relier »."
            }
        })
        SettingsButton(if (busy) "Vérification…" else "Vérifier et relier", enabled = !busy && server.isNotBlank() && token.isNotBlank()) {
            busy = true
            status = null
            onConnect(server.trim(), token.trim()) { error ->
                busy = false
                status = error ?: "LifeQuest est relié."
                if (error == null) token = ""
            }
        }
        status?.let {
            Text(it, color = Laiton.Coral, fontFamily = Laiton.Body, fontSize = 15.sp, modifier = Modifier.padding(vertical = 6.dp))
        }
        if (settings.configured) PaneLink("Délier", { onDisconnect(); token = ""; status = "LifeQuest est délié." })

        Spacer(Modifier.height(20.dp))
        Text("écran de veille", color = Laiton.Brass, fontFamily = Laiton.Pixel, fontSize = 18.sp)
        Toggle(
            "Fond d'écran de veille Laiton",
            "Remplace l'image actuelle de l'écran verrouillé.",
            settings.lockWallpaper, onLockWallpaper
        )
        if (settings.lockWallpaper) PaneNote("Se remet tout seul si une autre image le remplace. Coupe l'option pour en choisir une autre.")
        Toggle("N'afficher que l'heure du rendez-vous", null, settings.hideLockTitle, onHideLockTitle)

        Spacer(Modifier.height(20.dp))
        SettingsButton("Fermer", enabled = true, onClick = onClose)
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    tag: String,
    keyboard: KeyboardType,
    transformation: VisualTransformation,
    onChange: (String) -> Unit
) {
    Text(label, color = Laiton.Muted, fontFamily = Laiton.Body, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 3.dp))
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = Laiton.Cream, fontFamily = Laiton.Body, fontSize = 17.sp),
        cursorBrush = SolidColor(Laiton.Brass),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrect = false),
        visualTransformation = transformation,
        modifier = Modifier.fillMaxWidth().testTag(tag),
        decorationBox = { inner ->
            Box(
                Modifier
                    .background(Laiton.Panel, RoundedCornerShape(4.dp))
                    .border(1.dp, Laiton.Brass.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) { inner() }
        }
    )
}

@Composable
private fun SettingsButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val color = if (enabled) Laiton.Brass else Laiton.Brass.copy(alpha = 0.35f)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .heightIn(min = 48.dp)
            .background(Laiton.Panel, RoundedCornerShape(4.dp))
            .border(1.4.dp, color, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (enabled) Laiton.Cream else Laiton.Muted, fontFamily = Laiton.Body, fontSize = 17.sp)
    }
}

@Composable
private fun Toggle(label: String, note: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, color = Laiton.Cream, fontFamily = Laiton.Body, fontSize = 17.sp)
            note?.let { Text(it, color = Laiton.Muted, fontFamily = Laiton.Body, fontSize = 13.sp) }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Laiton.Ink,
                checkedTrackColor = Laiton.Brass,
                uncheckedThumbColor = Laiton.Muted,
                uncheckedTrackColor = Laiton.Panel,
                uncheckedBorderColor = Laiton.Muted
            )
        )
    }
}
