package com.alessio.forza.ui.account

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.alessio.forza.R
import com.alessio.forza.ui.LocalContainer
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.ListGroup
import com.alessio.forza.ui.components.ListRow
import com.alessio.forza.ui.theme.ForzaIcons

// The account part of the settings
@Composable
fun AccountSection(nav: NavHostController) {
    // account
    val account by LocalContainer.current.prefs.account.collectAsStateWithLifecycle()
    val a = account

    ListGroup {
        if (a == null) ListRow(stringResource(R.string.account_enter), divider = false,
            subtitle = stringResource(R.string.account_none), onClick = { nav.navigate(Routes.AUTH) },
            trailing = { Icon(ForzaIcons.Forward, null) })
        else ListRow(a.email, divider = false)
    }
}