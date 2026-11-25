package com.barathiraja.jk.ui.screens

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import com.barathiraja.jk.steps.rememberStepPermission
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.components.ProgressBar
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.Heading
import com.barathiraja.jk.ui.components.JkPage
import com.barathiraja.jk.ui.components.ProgressRing
import com.barathiraja.jk.ui.components.PageTitle
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.theme.plex
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.Icon
import kotlin.math.roundToInt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.domain.Health
import com.barathiraja.jk.ui.JkViewModel
import com.barathiraja.jk.ui.Routes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.TextButton

class Link(val icon: ImageVector, val title: String, val sub: String, val onClick: () -> Unit)

/** Several links in one card, one row each with a thin line between. */
@Composable
fun LinkGroup(links: List<Link>) {
    CardBox(padding = 0.dp) {
        Column {
            links.forEachIndexed { i, l ->
                if (i > 0) Box(Modifier.padding(start = 72.dp).fillMaxWidth().height(1.dp).background(Jk.Line))
                Row(Modifier.fillMaxWidth().clickable(onClick = l.onClick).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Jk.Well), contentAlignment = Alignment.Center) {
                        Icon(l.icon, null, Modifier.size(22.dp), tint = Jk.Ink)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(l.title, style = plex(16.sp, FontWeight.SemiBold), color = Jk.Ink)
                        Text(l.sub, style = plex(13.sp, line = 18.sp), color = Jk.Muted)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Jk.Muted)
                }
            }
        }
    }
}

@Composable
/** An icon on a quiet square, the same as the rows in [LinkGroup]. */
fun IconTile(icon: ImageVector) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Jk.Well),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Jk.Ink) }
}

@Composable
fun NavRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    LinkGroup(listOf(Link(icon, title, sub, onClick)))
}
