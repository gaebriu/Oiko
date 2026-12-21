package com.gaebriu.oiko.ui.goals

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.ui.components.EmptyState
import com.gaebriu.oiko.ui.tabInsets

@Composable
fun GoalsScreen() {
    val repository = LocalContext.current.container.repository
    val goals by repository.goals.collectAsStateWithLifecycle(initialValue = null)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = tabInsets(),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(stringResource(R.string.nav_goals)) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        if (goals?.isEmpty() != true) return@Scaffold
        EmptyState(
            title = stringResource(R.string.goals_empty_title),
            body = stringResource(R.string.goals_empty_body),
            modifier = Modifier.padding(padding),
        )
    }
}
