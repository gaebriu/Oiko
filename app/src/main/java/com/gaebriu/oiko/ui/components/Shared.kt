package com.gaebriu.oiko.ui.components

import android.annotation.SuppressLint
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.gaebriu.oiko.ui.LocalSharedScope

/**
 * The element that flies between a balance row and the balance screen. [text] scales the content
 * into the moving bounds, which suits text that changes size; shapes are redrawn at each size.
 */
// It reads the transition scopes from composition, so it is a composable helper, not a Modifier factory.
@SuppressLint("ModifierFactoryExtensionFunction")
@Composable
fun shared(key: String, text: Boolean = false): Modifier {
    val scope = LocalSharedScope.current ?: return Modifier
    val visibility = LocalNavAnimatedContentScope.current
    return with(scope) {
        val state = rememberSharedContentState(key)
        if (text) {
            Modifier.sharedBounds(state, visibility, resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.Center))
        } else {
            Modifier.sharedElement(state, visibility)
        }
    }
}
