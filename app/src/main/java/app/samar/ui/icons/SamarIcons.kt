package app.samar.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Haho line icons on a 24×24 grid, 1.8px stroke, round ends.
 * No eye icons (use the explicit "Original" pill instead).
 */
object SamarIcons {

    val Back: ImageVector by lazy { lineIcon("Back", "M14.5,5.5L8,12l6.5,6.5") }

    val ChevronRight: ImageVector by lazy { lineIcon("ChevronRight", "M9.5,5.5L16,12l-6.5,6.5") }

    val ArrowRight: ImageVector by lazy { lineIcon("ArrowRight", "M5,12h14", "M13,6l6,6l-6,6") }

    val Plus: ImageVector by lazy { lineIcon("Plus", "M12,5v14", "M5,12h14") }

    val Check: ImageVector by lazy { lineIcon("Check", "M5,12.5l4.8,4.8L19,7.5") }

    val Close: ImageVector by lazy { lineIcon("Close", "M6.5,6.5l11,11", "M17.5,6.5l-11,11") }

    val Trash: ImageVector by lazy {
        lineIcon(
            "Trash",
            "M4.5,7h15",
            "M9.5,7V4.5h5V7",
            "M6.5,7l1,13h9l1,-13",
            "M10.3,10.5v6",
            "M13.7,10.5v6",
        )
    }

    val Download: ImageVector by lazy {
        lineIcon("Download", "M12,4v11.5", "M7,10.5l5,5l5,-5", "M4.5,20h15")
    }

    val Share: ImageVector by lazy {
        lineIcon(
            "Share",
            "M18,5a3,3 0,1 0,0.01 0z",
            "M6,12a3,3 0,1 0,0.01 0z",
            "M18,19a3,3 0,1 0,0.01 0z",
            "M8.6,13.5l6.8,4",
            "M15.4,6.5l-6.8,4",
        )
    }

    val Sun: ImageVector by lazy {
        lineIcon(
            "Sun",
            "M12,8a4,4 0,1 1,0 8a4,4 0,0 1,0 -8",
            "M12,2.5v2", "M12,19.5v2", "M2.5,12h2", "M19.5,12h2",
            "M5.3,5.3l1.4,1.4", "M17.3,17.3l1.4,1.4",
            "M5.3,18.7l1.4,-1.4", "M17.3,6.7l1.4,-1.4",
        )
    }

    val Moon: ImageVector by lazy {
        lineIcon("Moon", "M12.5,3.5a7.5,7.5 0,0 0,8 8a8.5,8.5 0,1 1,-8 -8z")
    }

    val Settings: ImageVector by lazy {
        lineIcon(
            "Settings",
            "M12,3l7.8,4.5v9L12,21l-7.8,-4.5v-9z",
            "M12,9a3,3 0,1 1,0 6a3,3 0,0 1,0 -6",
        )
    }

    val Undo: ImageVector by lazy {
        lineIcon(
            "Undo",
            "M9,14L4,9l5,-5",
            "M4,9h10.5a5.5,5.5 0,0 1,0 11H11",
        )
    }

    val Alert: ImageVector by lazy {
        lineIcon(
            "Alert",
            "M12,3.5a8.5,8.5 0,1 1,0 17a8.5,8.5 0,0 1,0 -17",
            "M12,7.8v5",
            "M12,16v0.1",
        )
    }

    val Refresh: ImageVector by lazy {
        lineIcon(
            "Refresh",
            "M19.5,12a7.5,7.5 0,1 1,-2.2 -5.3L19.5,8.5",
            "M19.5,4v4.5H15",
        )
    }

    val ZoomOut: ImageVector by lazy {
        lineIcon(
            "ZoomOut",
            "M10.5,4a6.5,6.5 0,1 1,0 13a6.5,6.5 0,0 1,0 -13",
            "M15.3,15.3L20,20",
            "M7.5,10.5h6",
        )
    }

    val CompareArrows: ImageVector by lazy {
        lineIcon(
            "CompareArrows",
            "M4,9h14",
            "M14.5,5.5L18,9l-3.5,3.5",
            "M20,15H6",
            "M9.5,11.5L6,15l3.5,3.5",
        )
    }

    val Batch: ImageVector by lazy {
        lineIcon(
            "Batch",
            "M4,4h6.5v6.5H4z",
            "M13.5,4H20v6.5h-6.5z",
            "M4,13.5h6.5V20H4z",
            "M13.5,13.5H20V20h-6.5z",
        )
    }

    val Shield: ImageVector by lazy {
        lineIcon("Shield", "M12,3l7.5,2.5V11c0,5 -3.2,8.2 -7.5,10c-4.3,-1.8 -7.5,-5 -7.5,-10V5.5z")
    }

    val Photo: ImageVector by lazy {
        lineIcon(
            "Photo",
            "M5,4h14a2,2 0,0 1,2 2v12a2,2 0,0 1,-2 2H5a2,2 0,0 1,-2 -2V6a2,2 0,0 1,2 -2z",
            "M9,8.5a1.5,1.5 0,1 1,0 3a1.5,1.5 0,0 1,0 -3",
            "M21,15.5l-4,-4l-8,8.5",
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
