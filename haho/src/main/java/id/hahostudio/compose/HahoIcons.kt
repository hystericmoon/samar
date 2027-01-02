package id.hahostudio.compose

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Internal Haho line icons used by the library controls (24×24 grid, 1.8 stroke, round ends). */
object HahoIcons {
    val Check: ImageVector by lazy {
        lineIcon("Check", "M5,12.5l4.8,4.8L19,7.5")
    }

    val Back: ImageVector by lazy {
        lineIcon("Back", "M19,12H5", "M11.5,5.5L5,12l6.5,6.5")
    }

    val Alert: ImageVector by lazy {
        lineIcon(
            "Alert",
            "M12,3.5a8.5,8.5 0,1 1,0 17a8.5,8.5 0,0 1,0 -17",
            "M12,7.8v5",
            "M12,16v0.1",
        )
    }

    private fun lineIcon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
}
