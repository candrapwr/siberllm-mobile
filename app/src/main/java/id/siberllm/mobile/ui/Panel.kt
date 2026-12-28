package id.siberllm.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Panel(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        containerColor = colors.surface,
        scrimColor = Color.Black.copy(alpha = 0.42f),
        dragHandle = {
            Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.size(32.dp, 3.dp).background(colors.onSurfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(2.dp)))
            }
        }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            IconButton(onClose) {
                Icon(Icons.Outlined.Close, "Tutup", Modifier.size(20.dp), tint = colors.onSurfaceVariant)
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 18.dp), thickness = 0.5.dp)
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp), content = content)
    }
}
