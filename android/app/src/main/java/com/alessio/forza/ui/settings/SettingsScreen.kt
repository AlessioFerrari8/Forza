package com.alessio.forza.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.alessio.forza.R
import com.alessio.forza.ui.LocalContainer
import com.alessio.forza.ui.LocalUseLb
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.account.AccountSection
import com.alessio.forza.ui.components.Chip
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.ListGroup
import com.alessio.forza.ui.components.ListRow
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors

@Composable
fun SettingsScreen(nav: NavHostController) {
    val prefs = LocalContainer.current.prefs
    val lb = LocalUseLb.current
    Column(Modifier.fillMaxSize()) {
        ForzaTopBar(stringResource(R.string.settings_title), onBack = { nav.popBackStack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionLabel(stringResource(R.string.account_title), Modifier.padding(top = 4.dp))
            AccountSection(nav)

            SectionLabel(stringResource(R.string.settings_units))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.unit_kg), !lb, { prefs.setUseLb(false) })
                Chip(stringResource(R.string.unit_lb), lb, { prefs.setUseLb(true) })
            }
            Text(stringResource(R.string.settings_units_hint), style = MaterialTheme.typography.bodySmall,
                color = LocalForzaColors.current.muted, modifier = Modifier.padding(top = 8.dp))

            SectionLabel(stringResource(R.string.settings_targets))
            ListGroup {
                ListRow(stringResource(R.string.goals_title), divider = false, subtitle = stringResource(R.string.settings_targets_hint),
                    onClick = { nav.navigate(Routes.GOALS) }, trailing = { Icon(ForzaIcons.Forward, null) })
            }
        }
    }
}