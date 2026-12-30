package com.example.retrofutur.lockscreen

import android.content.Context
import android.graphics.Bitmap
import com.example.retrofutur.lifequest.LifeQuestSettings
import com.example.retrofutur.lifequest.LqEvent

/** STUB (contract): the public signatures are fixed, the bodies are to be written. */
object LockWallpaper {
    /** Draws the lock screen picture. [next] null = no line under the porthole. */
    fun render(context: Context, width: Int, height: Int, next: LqEvent?, hideTitle: Boolean): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    /** Sets the picture on the LOCK screen only, if it is turned on and if what it shows changed. True when it was set. */
    fun applyIfChanged(context: Context, settings: LifeQuestSettings, events: List<LqEvent>?, nowMillis: Long = System.currentTimeMillis()): Boolean = false
}
