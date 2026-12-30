package com.example.retrofutur.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retrofutur.ui.theme.Laiton

const val SEARCH_FIELD_TAG = "app_search"

/** Apps that have an icon in a launcher (visible thanks to the LAUNCHER <queries> of the manifest). */
fun launchableApps(context: Context): List<AppEntry> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.activityInfo.name) }
        .filter { it.packageName != context.packageName }
}

/** Full screen "autre chose…": a search field, then the three system actions at the bottom. */
@Composable
fun AppDrawer(
    apps: List<AppEntry>,
    onLaunch: (AppEntry) -> Unit,
    onSettings: () -> Unit,
    onLock: () -> Unit,
    onHomeSettings: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val results = remember(apps, query) { AppSearch.search(apps, query) }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Laiton.Ink)
            .pointerInput(Unit) {} // nothing goes through to the home screen
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = Laiton.Cream, fontFamily = Laiton.Body, fontSize = 20.sp),
            cursorBrush = SolidColor(Laiton.Brass),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { results.firstOrNull()?.let(onLaunch) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag(SEARCH_FIELD_TAG),
            decorationBox = { inner ->
                Box(
                    Modifier
                        .background(Laiton.Panel, RoundedCornerShape(4.dp))
                        .border(1.4.dp, Laiton.Brass, RoundedCornerShape(4.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    if (query.isEmpty()) {
                        Text("Chercher une application", color = Laiton.Muted, fontFamily = Laiton.Body, fontSize = 20.sp)
                    }
                    inner()
                }
            }
        )
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            results.forEach { app ->
                DrawerLine(app.label, 20) { onLaunch(app) }
            }
            if (query.isNotBlank() && results.isEmpty()) PaneNote("Aucune application à ce nom.")
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Laiton.Brass.copy(alpha = 0.45f)))
        DrawerLine("Réglages", 17, onSettings)
        DrawerLine("Verrouiller l'écran", 17, onLock)
        DrawerLine("Écran d'accueil par défaut", 17, onHomeSettings)
    }
}

@Composable
private fun DrawerLine(text: String, size: Int, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(text, color = Laiton.Cream, fontFamily = Laiton.Body, fontSize = size.sp)
    }
}
