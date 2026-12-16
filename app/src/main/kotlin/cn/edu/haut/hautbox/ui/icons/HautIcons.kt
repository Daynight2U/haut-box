package cn.edu.haut.hautbox.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * 轻量自绘矢量图标库（替代体积庞大的 material-icons-extended，0 额外依赖）。
 */
object HautIcons {

    private fun icon(
        name: String,
        block: androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private fun androidx.compose.ui.graphics.vector.ImageVector.Builder.strokePath(
        pathData: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ) {
        path(
            stroke = androidx.compose.ui.graphics.SolidColor(Color.White),
            strokeLineWidth = 1.85f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathData,
        )
    }

    val Calendar: ImageVector by lazy {
        icon("Calendar") {
            strokePath {
                moveTo(4f, 6.5f)
                curveTo(4f, 5.4f, 4.9f, 4.5f, 6f, 4.5f)
                horizontalLineTo(18f)
                curveTo(19.1f, 4.5f, 20f, 5.4f, 20f, 6.5f)
                verticalLineTo(18.5f)
                curveTo(20f, 19.6f, 19.1f, 20.5f, 18f, 20.5f)
                horizontalLineTo(6f)
                curveTo(4.9f, 20.5f, 4f, 19.6f, 4f, 18.5f)
                close()
                moveTo(8f, 2.5f); verticalLineTo(5.5f)
                moveTo(16f, 2.5f); verticalLineTo(5.5f)
                moveTo(4f, 9.5f); horizontalLineTo(20f)
                moveTo(8.5f, 13.5f); horizontalLineTo(11f)
                moveTo(13.5f, 13.5f); horizontalLineTo(16f)
                moveTo(8.5f, 16.5f); horizontalLineTo(12f)
            }
        }
    }

    val Exam: ImageVector by lazy {
        icon("Exam") {
            strokePath {
                moveTo(7f, 3.5f)
                horizontalLineTo(15f)
                lineTo(19f, 7.5f)
                verticalLineTo(19f)
                curveTo(19f, 20.1f, 18.1f, 21f, 17f, 21f)
                horizontalLineTo(7f)
                curveTo(5.9f, 21f, 5f, 20.1f, 5f, 19f)
                verticalLineTo(5.5f)
                curveTo(5f, 4.4f, 5.9f, 3.5f, 7f, 3.5f)
                close()
                moveTo(14.5f, 3.5f); verticalLineTo(8f); horizontalLineTo(19f)
                moveTo(8.5f, 12f); horizontalLineTo(15.5f)
                moveTo(8.5f, 15.5f); horizontalLineTo(13f)
            }
        }
    }

    val Grade: ImageVector by lazy {
        icon("Grade") {
            strokePath {
                moveTo(4f, 19.5f); horizontalLineTo(20f)
                moveTo(6.5f, 15.5f); lineTo(10.2f, 11.5f); lineTo(13.6f, 13.8f); lineTo(18.5f, 7.5f)
                moveTo(15.5f, 7.5f); horizontalLineTo(18.5f); verticalLineTo(10.5f)
            }
        }
    }

    val More: ImageVector by lazy {
        icon("More") {
            strokePath {
                moveTo(4.5f, 4.5f); horizontalLineTo(10.5f); verticalLineTo(10.5f); horizontalLineTo(4.5f); close()
                moveTo(13.5f, 4.5f); horizontalLineTo(19.5f); verticalLineTo(10.5f); horizontalLineTo(13.5f); close()
                moveTo(4.5f, 13.5f); horizontalLineTo(10.5f); verticalLineTo(19.5f); horizontalLineTo(4.5f); close()
                moveTo(13.5f, 16.5f); curveTo(13.5f, 14.8f, 14.8f, 13.5f, 16.5f, 13.5f)
                curveTo(18.2f, 13.5f, 19.5f, 14.8f, 19.5f, 16.5f)
                curveTo(19.5f, 18.2f, 18.2f, 19.5f, 16.5f, 19.5f)
                curveTo(14.8f, 19.5f, 13.5f, 18.2f, 13.5f, 16.5f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            strokePath {
                moveTo(19.5f, 12f)
                curveTo(19.5f, 16.1f, 16.1f, 19.5f, 12f, 19.5f)
                curveTo(7.9f, 19.5f, 4.5f, 16.1f, 4.5f, 12f)
                curveTo(4.5f, 7.9f, 7.9f, 4.5f, 12f, 4.5f)
                curveTo(14.5f, 4.5f, 16.7f, 5.7f, 18.1f, 7.6f)
                moveTo(19f, 4.5f); verticalLineTo(8f); horizontalLineTo(15.5f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        icon("Plus") {
            strokePath {
                moveTo(12f, 5f); verticalLineTo(19f)
                moveTo(5f, 12f); horizontalLineTo(19f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            strokePath {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val Back: ImageVector by lazy {
        icon("Back") {
            strokePath {
                moveTo(15f, 5.5f); lineTo(8.5f, 12f); lineTo(15f, 18.5f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        icon("ChevronDown") {
            strokePath {
                moveTo(6.5f, 9.5f); lineTo(12f, 15f); lineTo(17.5f, 9.5f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            strokePath {
                moveTo(9.5f, 6.5f); lineTo(15f, 12f); lineTo(9.5f, 17.5f)
            }
        }
    }

    val Wifi: ImageVector by lazy {
        icon("Wifi") {
            strokePath {
                moveTo(3.5f, 9.2f); curveTo(8.2f, 4.8f, 15.8f, 4.8f, 20.5f, 9.2f)
                moveTo(6.8f, 12.8f); curveTo(9.7f, 10.1f, 14.3f, 10.1f, 17.2f, 12.8f)
                moveTo(10.1f, 16.3f); curveTo(11.2f, 15.3f, 12.8f, 15.3f, 13.9f, 16.3f)
                moveTo(12f, 19.2f); horizontalLineTo(12.05f)
            }
        }
    }

    val Clock: ImageVector by lazy {
        icon("Clock") {
            strokePath {
                moveTo(12f, 3.5f)
                curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
                curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
                curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
                curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f)
                close()
                moveTo(12f, 7.5f); verticalLineTo(12f); lineTo(15.2f, 13.8f)
            }
        }
    }

    val Location: ImageVector by lazy {
        icon("Location") {
            strokePath {
                moveTo(12f, 20.5f)
                curveTo(12f, 20.5f, 18f, 14.6f, 18f, 10f)
                curveTo(18f, 6.7f, 15.3f, 4f, 12f, 4f)
                curveTo(8.7f, 4f, 6f, 6.7f, 6f, 10f)
                curveTo(6f, 14.6f, 12f, 20.5f, 12f, 20.5f)
                close()
                moveTo(12f, 8.2f); curveTo(13f, 8.2f, 13.8f, 9f, 13.8f, 10f)
                curveTo(13.8f, 11f, 13f, 11.8f, 12f, 11.8f)
                curveTo(11f, 11.8f, 10.2f, 11f, 10.2f, 10f)
                curveTo(10.2f, 9f, 11f, 8.2f, 12f, 8.2f)
            }
        }
    }

    val User: ImageVector by lazy {
        icon("User") {
            strokePath {
                moveTo(12f, 4.5f)
                curveTo(14f, 4.5f, 15.5f, 6f, 15.5f, 8f)
                curveTo(15.5f, 10f, 14f, 11.5f, 12f, 11.5f)
                curveTo(10f, 11.5f, 8.5f, 10f, 8.5f, 8f)
                curveTo(8.5f, 6f, 10f, 4.5f, 12f, 4.5f)
                close()
                moveTo(5.5f, 19.5f)
                curveTo(6.2f, 16.2f, 8.8f, 14.5f, 12f, 14.5f)
                curveTo(15.2f, 14.5f, 17.8f, 16.2f, 18.5f, 19.5f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            strokePath {
                moveTo(6f, 11f)
                horizontalLineTo(18f)
                curveTo(18.8f, 11f, 19.5f, 11.7f, 19.5f, 12.5f)
                verticalLineTo(18.5f)
                curveTo(19.5f, 19.3f, 18.8f, 20f, 18f, 20f)
                horizontalLineTo(6f)
                curveTo(5.2f, 20f, 4.5f, 19.3f, 4.5f, 18.5f)
                verticalLineTo(12.5f)
                curveTo(4.5f, 11.7f, 5.2f, 11f, 6f, 11f)
                close()
                moveTo(8.5f, 11f); verticalLineTo(8f)
                curveTo(8.5f, 6.1f, 10.1f, 4.5f, 12f, 4.5f)
                curveTo(13.9f, 4.5f, 15.5f, 6.1f, 15.5f, 8f)
                verticalLineTo(11f)
            }
        }
    }

    val Eye: ImageVector by lazy {
        icon("Eye") {
            strokePath {
                moveTo(3f, 12f); curveTo(5.6f, 7.6f, 8.8f, 6f, 12f, 6f)
                curveTo(15.2f, 6f, 18.4f, 7.6f, 21f, 12f)
                curveTo(18.4f, 16.4f, 15.2f, 18f, 12f, 18f)
                curveTo(8.8f, 18f, 5.6f, 16.4f, 3f, 12f)
                close()
                moveTo(12f, 10f); curveTo(13.1f, 10f, 14f, 10.9f, 14f, 12f)
                curveTo(14f, 13.1f, 13.1f, 14f, 12f, 14f)
                curveTo(10.9f, 14f, 10f, 13.1f, 10f, 12f)
                curveTo(10f, 10.9f, 10.9f, 10f, 12f, 10f)
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        icon("EyeOff") {
            strokePath {
                moveTo(4f, 4f); lineTo(20f, 20f)
                moveTo(9.8f, 6.3f); curveTo(10.5f, 6.1f, 11.2f, 6f, 12f, 6f)
                curveTo(15.2f, 6f, 18.4f, 7.6f, 21f, 12f)
                curveTo(20f, 13.7f, 18.8f, 15f, 17.4f, 16f)
                moveTo(6.2f, 8.2f); curveTo(4.9f, 9.2f, 3.8f, 10.5f, 3f, 12f)
                curveTo(5.6f, 16.4f, 8.8f, 18f, 12f, 18f)
                curveTo(13.2f, 18f, 14.4f, 17.8f, 15.5f, 17.3f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        icon("Bell") {
            strokePath {
                moveTo(18f, 15f)
                verticalLineTo(10.5f)
                curveTo(18f, 7.2f, 15.3f, 4.5f, 12f, 4.5f)
                curveTo(8.7f, 4.5f, 6f, 7.2f, 6f, 10.5f)
                verticalLineTo(15f)
                lineTo(4.2f, 17.2f)
                horizontalLineTo(19.8f)
                close()
                moveTo(10f, 19.5f); curveTo(10.5f, 20.4f, 11.2f, 20.8f, 12f, 20.8f)
                curveTo(12.8f, 20.8f, 13.5f, 20.4f, 14f, 19.5f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        icon("Repeat") {
            strokePath {
                moveTo(17f, 4.5f); lineTo(19.5f, 7f); lineTo(17f, 9.5f)
                moveTo(4.5f, 11f); verticalLineTo(9f)
                curveTo(4.5f, 7.9f, 5.4f, 7f, 6.5f, 7f); horizontalLineTo(19.5f)
                moveTo(7f, 19.5f); lineTo(4.5f, 17f); lineTo(7f, 14.5f)
                moveTo(19.5f, 13f); verticalLineTo(15f)
                curveTo(19.5f, 16.1f, 18.6f, 17f, 17.5f, 17f); horizontalLineTo(4.5f)
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        icon("Sparkles") {
            strokePath {
                moveTo(12f, 3.5f); lineTo(13.7f, 8.8f); lineTo(19f, 10.5f)
                lineTo(13.7f, 12.2f); lineTo(12f, 17.5f); lineTo(10.3f, 12.2f)
                lineTo(5f, 10.5f); lineTo(10.3f, 8.8f); close()
                moveTo(18f, 16.5f); verticalLineTo(20f)
                moveTo(16.2f, 18.25f); horizontalLineTo(19.8f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            strokePath {
                moveTo(5.5f, 12.5f); lineTo(10f, 17f); lineTo(18.5f, 7.5f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            strokePath {
                moveTo(4.5f, 7f); horizontalLineTo(19.5f)
                moveTo(9f, 7f); verticalLineTo(4.5f); horizontalLineTo(15f); verticalLineTo(7f)
                moveTo(7f, 7f); lineTo(8f, 19.5f); horizontalLineTo(16f); lineTo(17f, 7f)
            }
        }
    }

    val ExternalLink: ImageVector by lazy {
        icon("ExternalLink") {
            strokePath {
                moveTo(14f, 5f); horizontalLineTo(19f); verticalLineTo(10f)
                moveTo(10.5f, 13.5f); lineTo(19f, 5f)
                moveTo(18.5f, 14f); verticalLineTo(18f)
                curveTo(18.5f, 18.8f, 17.8f, 19.5f, 17f, 19.5f)
                horizontalLineTo(6f)
                curveTo(5.2f, 19.5f, 4.5f, 18.8f, 4.5f, 18f)
                verticalLineTo(7f)
                curveTo(4.5f, 6.2f, 5.2f, 5.5f, 6f, 5.5f); horizontalLineTo(10f)
            }
        }
    }

    val Radar: ImageVector by lazy {
        icon("Radar") {
            strokePath {
                moveTo(12f, 3.5f); curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
                curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
                curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
                curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f); close()
                moveTo(12f, 12f); lineTo(16.5f, 7.5f)
                moveTo(12f, 8.2f); curveTo(14.1f, 8.2f, 15.8f, 9.9f, 15.8f, 12f)
            }
        }
    }

    val WeekendGrid: ImageVector by lazy {
        icon("WeekendGrid") {
            strokePath {
                moveTo(4f, 5.5f); horizontalLineTo(20f); verticalLineTo(18.5f); horizontalLineTo(4f); close()
                moveTo(10.5f, 5.5f); verticalLineTo(18.5f)
                moveTo(15.5f, 5.5f); verticalLineTo(18.5f)
                moveTo(4f, 10.5f); horizontalLineTo(20f)
            }
        }
    }

    val Seat: ImageVector by lazy {
        icon("Seat") {
            strokePath {
                moveTo(7f, 4.5f); horizontalLineTo(17f); verticalLineTo(12f); horizontalLineTo(7f); close()
                moveTo(5.5f, 12f); horizontalLineTo(18.5f); verticalLineTo(16f); horizontalLineTo(5.5f); close()
                moveTo(7f, 16f); verticalLineTo(19.5f)
                moveTo(17f, 16f); verticalLineTo(19.5f)
            }
        }
    }

    val TodaySun: ImageVector by lazy {
        icon("TodaySun") {
            strokePath {
                moveTo(12f, 7.8f)
                curveTo(14.3f, 7.8f, 16.2f, 9.7f, 16.2f, 12f)
                curveTo(16.2f, 14.3f, 14.3f, 16.2f, 12f, 16.2f)
                curveTo(9.7f, 16.2f, 7.8f, 14.3f, 7.8f, 12f)
                curveTo(7.8f, 9.7f, 9.7f, 7.8f, 12f, 7.8f); close()
                moveTo(12f, 3.2f); verticalLineTo(5.2f)
                moveTo(12f, 18.8f); verticalLineTo(20.8f)
                moveTo(3.2f, 12f); horizontalLineTo(5.2f)
                moveTo(18.8f, 12f); horizontalLineTo(20.8f)
                moveTo(5.8f, 5.8f); lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f); lineTo(18.2f, 18.2f)
                moveTo(18.2f, 5.8f); lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f); lineTo(5.8f, 18.2f)
            }
        }
    }

    val Book: ImageVector by lazy {
        icon("Book") {
            strokePath {
                moveTo(4.5f, 5.5f)
                curveTo(4.5f, 4.7f, 5.2f, 4f, 6f, 4f)
                horizontalLineTo(12f); verticalLineTo(19.5f)
                curveTo(10.5f, 18.5f, 8.2f, 18.2f, 4.5f, 18.5f); close()
                moveTo(19.5f, 5.5f)
                curveTo(19.5f, 4.7f, 18.8f, 4f, 18f, 4f)
                horizontalLineTo(12f); verticalLineTo(19.5f)
                curveTo(13.5f, 18.5f, 15.8f, 18.2f, 19.5f, 18.5f); close()
            }
        }
    }

    val Bolt: ImageVector by lazy {
        icon("Bolt") {
            strokePath {
                moveTo(13.2f, 3.5f); lineTo(6f, 13.2f); horizontalLineTo(12f)
                lineTo(10.8f, 20.5f); lineTo(18f, 10.8f); horizontalLineTo(12f); close()
            }
        }
    }

    val Timer: ImageVector by lazy {
        icon("Timer") {
            strokePath {
                moveTo(9.5f, 3.2f); horizontalLineTo(14.5f)
                moveTo(12f, 13.5f); lineTo(15f, 10.5f)
                moveTo(12f, 6f)
                curveTo(16.1f, 6f, 19.5f, 9.4f, 19.5f, 13.5f)
                curveTo(19.5f, 17.6f, 16.1f, 21f, 12f, 21f)
                curveTo(7.9f, 21f, 4.5f, 17.6f, 4.5f, 13.5f)
                curveTo(4.5f, 9.4f, 7.9f, 6f, 12f, 6f); close()
            }
        }
    }

    val Building: ImageVector by lazy {
        icon("Building") {
            strokePath {
                moveTo(5f, 20.5f); verticalLineTo(5.5f); horizontalLineTo(14f); verticalLineTo(20.5f)
                moveTo(14f, 10.5f); horizontalLineTo(19f); verticalLineTo(20.5f)
                moveTo(3.5f, 20.5f); horizontalLineTo(20.5f)
                moveTo(8f, 9f); horizontalLineTo(11f)
                moveTo(8f, 12.5f); horizontalLineTo(11f)
                moveTo(8f, 16f); horizontalLineTo(11f)
            }
        }
    }

    val Calculator: ImageVector by lazy {
        icon("Calculator") {
            strokePath {
                moveTo(6f, 3.5f); horizontalLineTo(18f)
                curveTo(18.8f, 3.5f, 19.5f, 4.2f, 19.5f, 5f)
                verticalLineTo(19f)
                curveTo(19.5f, 19.8f, 18.8f, 20.5f, 18f, 20.5f)
                horizontalLineTo(6f)
                curveTo(5.2f, 20.5f, 4.5f, 19.8f, 4.5f, 19f)
                verticalLineTo(5f)
                curveTo(4.5f, 4.2f, 5.2f, 3.5f, 6f, 3.5f); close()
                moveTo(7.5f, 7f); horizontalLineTo(16.5f); verticalLineTo(10f); horizontalLineTo(7.5f); close()
                moveTo(8f, 13.5f); horizontalLineTo(9.5f)
                moveTo(12f, 13.5f); horizontalLineTo(13.5f)
                moveTo(15.5f, 13.5f); horizontalLineTo(16.5f)
                moveTo(8f, 17f); horizontalLineTo(9.5f)
                moveTo(12f, 17f); horizontalLineTo(13.5f)
                moveTo(15.5f, 17f); horizontalLineTo(16.5f)
            }
        }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            strokePath {
                moveTo(16.5f, 6.5f); circle(16.5f, 6.5f, 2.2f)
                moveTo(6.5f, 12f); circle(6.5f, 12f, 2.2f)
                moveTo(16.5f, 17.5f); circle(16.5f, 17.5f, 2.2f)
                moveTo(8.5f, 10.9f); lineTo(14.5f, 7.6f)
                moveTo(8.5f, 13.1f); lineTo(14.5f, 16.4f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        icon("Edit") {
            strokePath {
                moveTo(4.5f, 19.5f); lineTo(5.5f, 15.2f); lineTo(16.2f, 4.5f)
                lineTo(19.5f, 7.8f); lineTo(8.8f, 18.5f); close()
                moveTo(13.8f, 6.9f); lineTo(17.1f, 10.2f)
            }
        }
    }

    val Play: ImageVector by lazy {
        icon("Play") {
            strokePath {
                moveTo(7f, 5f); lineTo(19f, 12f); lineTo(7f, 19f); close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            strokePath {
                moveTo(7.5f, 5.5f); verticalLineTo(18.5f)
                moveTo(16.5f, 5.5f); verticalLineTo(18.5f)
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            strokePath {
                moveTo(11f, 4.5f)
                curveTo(14.6f, 4.5f, 17.5f, 7.4f, 17.5f, 11f)
                curveTo(17.5f, 14.6f, 14.6f, 17.5f, 11f, 17.5f)
                curveTo(7.4f, 17.5f, 4.5f, 14.6f, 4.5f, 11f)
                curveTo(4.5f, 7.4f, 7.4f, 4.5f, 11f, 4.5f); close()
                moveTo(15.8f, 15.8f); lineTo(19.8f, 19.8f)
            }
        }
    }

    val Phone: ImageVector by lazy {
        icon("Phone") {
            strokePath {
                moveTo(6.2f, 4.5f); horizontalLineTo(9.2f); lineTo(10.5f, 8.2f)
                lineTo(8.5f, 9.8f)
                curveTo(9.6f, 12.1f, 11.9f, 14.4f, 14.2f, 15.5f)
                lineTo(15.8f, 13.5f); lineTo(19.5f, 14.8f); verticalLineTo(17.8f)
                curveTo(19.5f, 18.8f, 18.6f, 19.5f, 17.6f, 19.5f)
                curveTo(10.3f, 19.1f, 4.9f, 13.7f, 4.5f, 6.4f)
                curveTo(4.5f, 5.4f, 5.2f, 4.5f, 6.2f, 4.5f); close()
            }
        }
    }

    val Copy: ImageVector by lazy {
        icon("Copy") {
            strokePath {
                moveTo(8.5f, 8.5f); horizontalLineTo(18.5f); verticalLineTo(19.5f); horizontalLineTo(8.5f); close()
                moveTo(5.5f, 15.5f); verticalLineTo(5.5f); horizontalLineTo(15.5f)
            }
        }
    }

    val Undo: ImageVector by lazy {
        icon("Undo") {
            strokePath {
                moveTo(8f, 7f); lineTo(4.5f, 10.5f); lineTo(8f, 14f)
                moveTo(4.5f, 10.5f); horizontalLineTo(14.5f)
                curveTo(17.5f, 10.5f, 19.5f, 12.5f, 19.5f, 15.2f)
                curveTo(19.5f, 17.6f, 17.5f, 19.5f, 14.8f, 19.5f)
                horizontalLineTo(11f)
            }
        }
    }

    val ListView: ImageVector by lazy {
        icon("ListView") {
            strokePath {
                moveTo(8.5f, 6.5f); horizontalLineTo(19.5f)
                moveTo(8.5f, 12f); horizontalLineTo(19.5f)
                moveTo(8.5f, 17.5f); horizontalLineTo(19.5f)
                moveTo(4.5f, 6.5f); horizontalLineTo(5.2f)
                moveTo(4.5f, 12f); horizontalLineTo(5.2f)
                moveTo(4.5f, 17.5f); horizontalLineTo(5.2f)
            }
        }
    }

    private fun androidx.compose.ui.graphics.vector.PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        curveTo(cx + r, cy + r * 0.55f, cx + r * 0.55f, cy + r, cx, cy + r)
        curveTo(cx - r * 0.55f, cy + r, cx - r, cy + r * 0.55f, cx - r, cy)
        curveTo(cx - r, cy - r * 0.55f, cx - r * 0.55f, cy - r, cx, cy - r)
        curveTo(cx + r * 0.55f, cy - r, cx + r, cy - r * 0.55f, cx + r, cy)
        close()
    }
}

/**
 * 与 App 图标同源的「Luminous Prism Box」矢量徽标（Compose Canvas 实时绘制，任意分辨率锐利）。
 */
@Composable
fun HautLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val corner = w * 0.24f

        // 1. 圆角深蓝底板 + 光晕
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF0A1738), Color(0xFF0F2458), Color(0xFF071028)),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
            cornerRadius = CornerRadius(corner, corner),
        )
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x552563EB), Color.Transparent),
                center = Offset(w * 0.36f, h * 0.26f),
                radius = w * 0.72f,
            ),
            cornerRadius = CornerRadius(corner, corner),
        )
        drawRoundRect(
            color = Color(0x38FFFFFF),
            style = Stroke(width = w * 0.015f),
            cornerRadius = CornerRadius(corner, corner),
        )

        // 2. 棱柱几何体
        val cx = w * 0.5f
        val cy = h * 0.51f
        val r = w * 0.31f
        val dx = r * cos(Math.toRadians(30.0)).toFloat()
        val dy = r * sin(Math.toRadians(30.0)).toFloat()

        val t = Offset(cx, cy - r)
        val tr = Offset(cx + dx, cy - dy)
        val br = Offset(cx + dx, cy + dy)
        val b = Offset(cx, cy + r)
        val bl = Offset(cx - dx, cy + dy)
        val tl = Offset(cx - dx, cy - dy)
        val c = Offset(cx, cy - r * 0.02f)

        val leftPath = Path().apply {
            moveTo(tl.x, tl.y); lineTo(c.x, c.y); lineTo(b.x, b.y); lineTo(bl.x, bl.y); close()
        }
        drawPath(
            path = leftPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF1E40AF), Color(0xFF0F2460)),
                start = tl,
                end = b,
            ),
        )

        val rightPath = Path().apply {
            moveTo(c.x, c.y); lineTo(tr.x, tr.y); lineTo(br.x, br.y); lineTo(b.x, b.y); close()
        }
        drawPath(
            path = rightPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8)),
                start = c,
                end = br,
            ),
        )

        val topPath = Path().apply {
            moveTo(t.x, t.y); lineTo(tr.x, tr.y); lineTo(c.x, c.y); lineTo(tl.x, tl.y); close()
        }
        drawPath(
            path = topPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFA5F3FC), Color(0xFF38BDF8), Color(0xFF2563EB)),
                start = Offset(tl.x, t.y),
                end = Offset(tr.x, c.y),
            ),
        )

        // Y-spine 棱线高光
        drawLine(Color(0xDCE0F2FE), tl, c, strokeWidth = w * 0.014f, cap = StrokeCap.Round)
        drawLine(Color(0xDCE0F2FE), c, tr, strokeWidth = w * 0.014f, cap = StrokeCap.Round)
        drawLine(Color(0xAA93C5FD), c, b, strokeWidth = w * 0.013f, cap = StrokeCap.Round)

        // 3. 建筑感立体 H 徽记
        val uL = 0.42f
        val lx = tl.x + (c.x - tl.x) * uL
        val lyTop = tl.y + (c.y - tl.y) * uL + r * 0.25f
        val lyBot = bl.y + (b.y - bl.y) * uL - r * 0.17f

        val uR = 0.58f
        val rx = c.x + (tr.x - c.x) * uR
        val ryTop = c.y + (tr.y - c.y) * uR + r * 0.25f
        val ryBot = b.y + (br.y - b.y) * uR - r * 0.17f

        val lyMid = (lyTop + lyBot) * 0.5f
        val ryMid = (ryTop + ryBot) * 0.5f
        val cMidY = lyMid + (cx - lx) * (dy / dx)
        val strokeW = w * 0.036f

        drawLine(Color(0xF0DBEEFF), Offset(lx, lyTop), Offset(lx, lyBot), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(Color(0xFFF8FAFF), Offset(rx, ryTop), Offset(rx, ryBot), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(Color(0xF0DBEEFF), Offset(lx, lyMid), Offset(cx, cMidY), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(Color(0xFFFFFFFF), Offset(cx, cMidY), Offset(rx, ryMid), strokeWidth = strokeW, cap = StrokeCap.Round)
    }
}
