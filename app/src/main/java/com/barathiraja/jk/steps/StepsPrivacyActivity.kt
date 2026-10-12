package com.barathiraja.jk.steps

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.JkTheme
import com.barathiraja.jk.ui.theme.plex

/** What JK does with steps, shown when someone asks from Health Connect's permission screens. */
class StepsPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            JkTheme(com.barathiraja.jk.data.ThemeMode.SYSTEM) {
                Column(Modifier.fillMaxSize().background(Jk.Paper).statusBarsPadding().padding(24.dp)) {
                    Text(stringResource(R.string.steps_in_jk), style = plex(24.sp, FontWeight.Bold), color = Jk.Ink)
                    Text(
                        stringResource(R.string.jk_reads_only_your_daily_step) +
                            stringResource(R.string.chart_and_the_calories_walking_burned) +
                            stringResource(R.string.stay_on_this_phone_they_aren) +
                            stringResource(R.string.health_connect_at_any_time),
                        Modifier.padding(top = 12.dp), style = plex(16.sp, line = 23.sp), color = Jk.Ink,
                    )
                    PlainButton(stringResource(R.string.close), { finish() }, Modifier.padding(top = 24.dp))
                }
            }
        }
    }
}
