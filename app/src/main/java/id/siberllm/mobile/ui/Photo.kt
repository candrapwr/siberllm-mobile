package id.siberllm.mobile.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun Photo(name: String, modifier: Modifier) {
    val folder = LocalContext.current.filesDir
    val bitmap by produceState<android.graphics.Bitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(File(folder, name).path, BitmapFactory.Options().apply { inSampleSize = 2 })
        }
    }
    bitmap?.let { Image(it.asImageBitmap(), "Gambar terlampir", modifier, contentScale = ContentScale.Fit) }
}
