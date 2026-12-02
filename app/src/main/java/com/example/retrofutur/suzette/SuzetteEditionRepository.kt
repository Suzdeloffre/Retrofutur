package com.example.retrofutur.suzette

import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/** Contract of The Suzette Time's read-only provider (F24, see its docs/contrat-edition.md). */
object SuzetteEditionContract {
    const val PACKAGE_NAME = "com.example.thesuzettetime"
    const val AUTHORITY = "com.example.thesuzettetime.provider"
    const val CONTENT_URI = "content://$AUTHORITY/edition"
    const val PERMISSION_READ = "$PACKAGE_NAME.permission.READ_EDITION"

    object Columns {
        const val STATE = "state"
    }

    const val STATE_ABSENT = "absente"
    const val STATE_UNREAD = "non_lue"
    const val STATE_READ = "lue"
}

/** State of today's edition. Anything unreadable (app missing, permission denied, bad data) is [ABSENT]. */
enum class SuzetteEditionState { ABSENT, UNREAD, READ }

object SuzetteEditionRepository {

    private val contentUri = Uri.parse(SuzetteEditionContract.CONTENT_URI)

    /** Reads the state once. Never throws: a missing app or a refused permission gives [SuzetteEditionState.ABSENT]. */
    suspend fun loadState(context: Context): SuzetteEditionState =
        withContext(Dispatchers.IO) { readState(context) }

    private fun readState(context: Context): SuzetteEditionState = runCatching {
        if (!isInstalled(context)) return@runCatching SuzetteEditionState.ABSENT
        val cursor = context.contentResolver.query(contentUri, null, null, null, null)
            ?: return@runCatching SuzetteEditionState.ABSENT
        cursor.use { c ->
            if (!c.moveToFirst()) return@use SuzetteEditionState.ABSENT
            val idx = c.getColumnIndex(SuzetteEditionContract.Columns.STATE)
            if (idx < 0) return@use SuzetteEditionState.ABSENT
            when (c.getString(idx)) {
                SuzetteEditionContract.STATE_UNREAD -> SuzetteEditionState.UNREAD
                SuzetteEditionContract.STATE_READ -> SuzetteEditionState.READ
                else -> SuzetteEditionState.ABSENT
            }
        }
    }.getOrDefault(SuzetteEditionState.ABSENT) // SecurityException (permission refused), provider crash...

    /** Emits the current state, then again after every change notified by The Suzette Time. */
    fun observe(context: Context): Flow<SuzetteEditionState> = callbackFlow {
        val resolver = context.applicationContext.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(readState(context))
            }
        }
        // Registering an observer on a provider that is not installed is harmless
        runCatching { resolver.registerContentObserver(contentUri, true, observer) }
        trySend(readState(context))
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.flowOn(Dispatchers.IO)

    /**
     * The letter screen of The Suzette Time, exported behind the READ_EDITION permission that Retrofutur holds.
     */
    fun letterIntent(): Intent =
        Intent().setClassName(SuzetteEditionContract.PACKAGE_NAME, "${SuzetteEditionContract.PACKAGE_NAME}.ui.LetterActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Fallback when the letter screen cannot be started (older version of the app): its launch intent. */
    fun openIntent(context: Context): Intent? =
        context.packageManager.getLaunchIntentForPackage(SuzetteEditionContract.PACKAGE_NAME)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Opens the letter directly, else the app. Returns false when the app is not installed (nothing started). */
    fun open(context: Context): Boolean {
        if (!isInstalled(context)) return false
        if (runCatching { context.startActivity(letterIntent()) }.isSuccess) return true
        val intent = openIntent(context) ?: return false
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun isInstalled(context: Context): Boolean =
        runCatching {
            context.packageManager.getPackageInfo(SuzetteEditionContract.PACKAGE_NAME, 0)
            true
        }.getOrDefault(false)
}
