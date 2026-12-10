package hi3.hashkit.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import hi3.hashkit.R
import hi3.hashkit.ui.theme.HiBrand

/**
 * One settings section. [group] is the header string it sits under (0 for none), [keywords]
 * are the labels inside it that search should find, [summary] is shown while it is closed,
 * and a [pinned] section is always open.
 */
internal class SectionSpec(
    @param:androidx.annotation.StringRes val group: Int,
    val title: String,
    val keywords: List<String> = emptyList(),
    val summary: String? = null,
    val pinned: Boolean = false,
    val content: @Composable () -> Unit,
) {
    fun matches(query: String): Boolean {
        val q = query.trim()
        return q.isEmpty() || title.contains(q, ignoreCase = true) ||
            keywords.any { it.contains(q, ignoreCase = true) }
    }
}

@Composable
internal fun words(vararg ids: Int): List<String> = ids.map { stringResource(it) }

@Composable
internal fun onOff(on: Boolean): String = stringResource(if (on) R.string.common_on else R.string.common_off)

@Composable
internal fun SettingsSearchField(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(stringResource(R.string.set_search_hint)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.common_close))
                }
            }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
}

@Composable
internal fun GroupHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = HiBrand.accent,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp),
    )
}

@Composable
internal fun SectionCard(spec: SectionSpec, open: Boolean, onToggle: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HiBrand.surface),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !spec.pinned, role = Role.Button, onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(
                    spec.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (open) HiBrand.textPrimary else HiBrand.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                spec.summary?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = HiBrand.textSecondary)
                }
                if (!spec.pinned) {
                    Icon(
                        if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = HiBrand.textSecondary,
                    )
                }
            }
            AnimatedVisibility(visible = open) {
                Column(
                    Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) { spec.content() }
            }
        }
    }
}
