package id.siberllm.mobile.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private fun lineIcon(name: String, path: String, strokeWidth: Float = 1.8f) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        stroke = SolidColor(Color.Black), strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
    ).build()

internal val chatIcon = lineIcon("Chat", "M5 4H19Q21 4 21 6V15Q21 17 19 17H10L5 21V17Q3 17 3 15V6Q3 4 5 4Z M8 10.5H16")
internal val modelIcon = lineIcon("Model", "M7 5H17Q19 5 19 7V17Q19 19 17 19H7Q5 19 5 17V7Q5 5 7 5Z M9 9H15V15H9Z M9 2V5 M15 2V5 M9 19V22 M15 19V22 M2 9H5 M2 15H5 M19 9H22 M19 15H22")
internal val modelWelcomeIcon = lineIcon(
    "Chip model",
    "M6 4.5H18Q19.5 4.5 19.5 6V18Q19.5 19.5 18 19.5H6Q4.5 19.5 4.5 18V6Q4.5 4.5 6 4.5Z " +
        "M8 2V4.5 M12 2V4.5 M16 2V4.5 M8 19.5V22 M12 19.5V22 M16 19.5V22 " +
        "M2 8H4.5 M2 12H4.5 M2 16H4.5 M19.5 8H22 M19.5 12H22 M19.5 16H22 " +
        "M12 8.8C10.9 7.4 9 8 9 9.4C7.5 9.5 7.2 11.4 8.3 12.1C7.4 13.3 8.2 14.7 9.4 14.7C9.4 16.1 11.1 16.5 12 15.4Z " +
        "M12 8.8C13.1 7.4 15 8 15 9.4C16.5 9.5 16.8 11.4 15.7 12.1C16.6 13.3 15.8 14.7 14.6 14.7C14.6 16.1 12.9 16.5 12 15.4 " +
        "M9 9.4Q9.4 10.5 10.4 10.7 M8.3 12.1Q9.5 11.8 10.2 12.8 M9.4 14.7Q10.5 14.5 10.8 13.7 " +
        "M15 9.4Q14.6 10.5 13.6 10.7 M15.7 12.1Q14.5 11.8 13.8 12.8 M14.6 14.7Q13.5 14.5 13.2 13.7",
    strokeWidth = 1.05f
)
internal val importIcon = lineIcon("Impor", "M12 15V3 M7 8L12 3L17 8 M4 14V19Q4 21 6 21H18Q20 21 20 19V14")
internal val downloadIcon = lineIcon("Unduh", "M12 3V15 M7 10L12 15L17 10 M4 14V19Q4 21 6 21H18Q20 21 20 19V14")
internal val playIcon = lineIcon("Mulai", "M8 5L19 12L8 19Z")
internal val stopIcon = lineIcon("Hentikan", "M7 7H17V17H7Z")
internal val fileIcon = lineIcon("File", "M6 3H14L19 8V20Q19 21 18 21H6Q5 21 5 20V4Q5 3 6 3Z M14 3V8H19 M8 12H16 M8 16H14")
internal val historyIcon = lineIcon("Riwayat", "M3 6H11 M3 12H8 M3 18H7 M21 13.5A5.5 5.5 0 1 1 10 13.5A5.5 5.5 0 1 1 21 13.5 M15.5 10.5V14L18 15")
internal val newChatIcon = lineIcon("Chat baru", "M13 4H6Q4 4 4 6V18Q4 20 6 20H18Q20 20 20 18V12 M9 15L10 11L18 3L21 6L13 14Z")
internal val sendIcon = lineIcon("Kirim", "M12 20V4 M5 11L12 4L19 11")

internal val serverIcon = lineIcon("Server", "M5 4H19Q21 4 21 6V9Q21 11 19 11H5Q3 11 3 9V6Q3 4 5 4Z M5 14H19Q21 14 21 16V19Q21 21 19 21H5Q3 21 3 19V16Q3 14 5 14Z M7 7.5H8 M7 17.5H8 M12 7.5H17 M12 17.5H17")
