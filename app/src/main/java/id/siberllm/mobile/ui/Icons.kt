package id.siberllm.mobile.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private fun lineIcon(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
    ).build()

internal val chatIcon = lineIcon("Chat", "M5 4H19Q21 4 21 6V15Q21 17 19 17H10L5 21V17Q3 17 3 15V6Q3 4 5 4Z M8 10.5H16")
internal val modelIcon = lineIcon("Model", "M7 5H17Q19 5 19 7V17Q19 19 17 19H7Q5 19 5 17V7Q5 5 7 5Z M9 9H15V15H9Z M9 2V5 M15 2V5 M9 19V22 M15 19V22 M2 9H5 M2 15H5 M19 9H22 M19 15H22")
internal val fileIcon = lineIcon("File", "M6 3H14L19 8V20Q19 21 18 21H6Q5 21 5 20V4Q5 3 6 3Z M14 3V8H19 M8 12H16 M8 16H14")
internal val historyIcon = lineIcon("Riwayat", "M3 6H11 M3 12H8 M3 18H7 M21 13.5A5.5 5.5 0 1 1 10 13.5A5.5 5.5 0 1 1 21 13.5 M15.5 10.5V14L18 15")
internal val newChatIcon = lineIcon("Chat baru", "M13 4H6Q4 4 4 6V18Q4 20 6 20H18Q20 20 20 18V12 M9 15L10 11L18 3L21 6L13 14Z")
internal val sendIcon = lineIcon("Kirim", "M12 20V4 M5 11L12 4L19 11")

internal val serverIcon = lineIcon("Server", "M5 4H19Q21 4 21 6V9Q21 11 19 11H5Q3 11 3 9V6Q3 4 5 4Z M5 14H19Q21 14 21 16V19Q21 21 19 21H5Q3 21 3 19V16Q3 14 5 14Z M7 7.5H8 M7 17.5H8 M12 7.5H17 M12 17.5H17")
