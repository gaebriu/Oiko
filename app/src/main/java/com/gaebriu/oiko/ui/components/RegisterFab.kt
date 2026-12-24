package com.gaebriu.oiko.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.ui.theme.SmoothCornerShape

/**
 * The + that opens the FAB Menu with the four kinds of transaction. Material's toggle button is
 * built on a plain rounded rectangle, so this one is drawn here to keep the squircle corners.
 */
@Composable
fun RegisterFab(visible: Boolean, transferEnabled: Boolean, onRegister: (MovementType) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(expanded) { expanded = false }
    val items = buildList {
        add(Triple(MovementType.IN, R.string.type_in, R.drawable.ic_south_west))
        add(Triple(MovementType.OUT, R.string.type_out, R.drawable.ic_north_east))
        if (transferEnabled) add(Triple(MovementType.TRANSFER, R.string.type_transfer, R.drawable.ic_swap_horiz))
        add(Triple(MovementType.ADJUST, R.string.type_adjust, R.drawable.ic_balance))
    }
    AnimatedVisibility(
        visible = visible || expanded,
        enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
        exit = scaleOut(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
    ) {
        // One group, so TalkBack goes from the + to its options and not to whatever is under them.
        FloatingActionButtonMenu(expanded = expanded, modifier = Modifier.semantics { isTraversalGroup = true }, button = { ToggleFab(expanded) { expanded = !expanded } }) {
            for ((type, label, icon) in items) {
                FloatingActionButtonMenuItem(
                    onClick = { expanded = false; onRegister(type) },
                    modifier = Modifier.semantics { role = Role.Button },
                    text = { Text(stringResource(label)) },
                    icon = { Icon(painterResource(icon), contentDescription = null) },
                )
            }
        }
    }
}

/** 80 dp with 20 dp corners when closed, a 56 dp circle with × when open. */
@Composable
private fun ToggleFab(expanded: Boolean, onClick: () -> Unit) {
    val progress by animateFloatAsState(if (expanded) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "fab")
    val colors = MaterialTheme.colorScheme
    val shape = SmoothCornerShape(lerp(20.dp, 28.dp, progress))
    Box(
        Modifier
            .size(lerp(80.dp, 56.dp, progress))
            .shadow(6.dp, shape)
            .clip(shape)
            .background(lerp(colors.primaryContainer, colors.primary, progress.coerceIn(0f, 1f)))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { traversalIndex = -1f }, // before the options, which are above it
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_add),
            contentDescription = stringResource(if (expanded) R.string.fab_close else R.string.fab_open),
            modifier = Modifier.size(lerp(28.dp, 24.dp, progress)).rotate(45f * progress),
            tint = lerp(colors.onPrimaryContainer, colors.onPrimary, progress.coerceIn(0f, 1f)),
        )
    }
}
