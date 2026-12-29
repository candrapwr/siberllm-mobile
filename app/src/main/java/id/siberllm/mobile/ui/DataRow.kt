package id.siberllm.mobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun DataRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true,
    selected: Boolean = false,
    status: String? = null,
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = controlShape, color = colors.surface) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clickable(enabled = enabled, onClick = onClick)
                    .heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = controlShape, color = colors.surfaceContainer, contentColor = colors.primary) {
                    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                        Icon(icon, null, Modifier.size(18.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = subtitleColor)
                    status?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = colors.primary)
                    }
                }
                if (selected) {
                    Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = colors.primary)
                } else if (onDelete == null) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                }
            }
            if (onDelete != null) IconButton(onDelete) {
                Icon(Icons.Outlined.Delete, "Hapus $title", Modifier.size(18.dp), tint = colors.onSurfaceVariant)
            }
        }
    }
}
