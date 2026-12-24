package app.nimbus.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nimbus.ui.theme.Nimbus

private val SLOT = 34.dp
private val PILL_HEIGHT = 30.dp

/** Two icons in a pill with a highlight that slides to the selected one. Tapping anywhere on it switches. */
@Composable
fun ViewPill(firstIcon: Int, secondIcon: Int, second: Boolean, onChange: (Boolean) -> Unit, description: String, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val x by animateDpAsState(if (second) SLOT else 0.dp, tween(260, easing = FastOutSlowInEasing), label = "pill")
    Box(
        modifier
            .clip(CircleShape)
            .background(c.surfaceRaised)
            .semantics { contentDescription = description }
            .clickable(role = Role.Switch) { onChange(!second) }
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .offset(x = x)
                .size(SLOT, PILL_HEIGHT - 6.dp)
                .clip(CircleShape)
                .background(c.text.copy(alpha = 0.16f)),
        )
        Row {
            listOf(firstIcon, secondIcon).forEachIndexed { i, icon ->
                val tint by animateColorAsState(if ((i == 1) == second) c.text else c.textTertiary, tween(260), label = "pillTint")
                Box(Modifier.size(SLOT, PILL_HEIGHT - 6.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
