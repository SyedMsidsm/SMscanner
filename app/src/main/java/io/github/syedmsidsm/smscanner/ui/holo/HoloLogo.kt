package io.github.syedmsidsm.smscanner.ui.holo

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

/**
 * Exact D2 logo (SPEC 3.4) drawn from Montserrat ExtraBold vector paths — no runtime logo font needed.
 * Supports static rendering (for 32 dp action bar / welcome badges) and animated rendering (for opening screen).
 */
@Composable
fun SMscannerLogo(
    modifier: Modifier = Modifier,
    showTileBackground: Boolean = true,
    cornersProgress: Float = 1f,
    scanProgress: Float = 1f,
    showScanLine: Boolean = true,
    lettersAlpha: Float = 1f,
) {
    val smPath = remember { PathParser().parsePathString(SM_PATH_DATA).toPath() }
    val tlCorner = remember { PathParser().parsePathString("M200,310 V200 H310").toPath() }
    val trCorner = remember { PathParser().parsePathString("M714,200 H824 V310").toPath() }
    val brCorner = remember { PathParser().parsePathString("M824,714 V824 H714").toPath() }
    val blCorner = remember { PathParser().parsePathString("M310,824 H200 V714").toPath() }

    Canvas(modifier = modifier) {
        val s = minOf(size.width, size.height) / 1024f
        scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
            if (showTileBackground) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF2A2A2A), Color(0xFF121212)),
                        startY = 0f,
                        endY = 1024f,
                    ),
                    size = Size(1024f, 1024f),
                )
            }

            // Scan line travels from y=200 down to y=512 (SPEC 3.4 & Opening screen Main.html)
            val lineY = 200f + (512f - 200f) * scanProgress.coerceIn(0f, 1f)

            if (showScanLine) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x0033D69B), Color(0x5733D69B)),
                        startY = lineY - 84f,
                        endY = lineY,
                    ),
                    topLeft = Offset(200f, lineY - 84f),
                    size = Size(624f, 84f),
                )
            }

            if (lettersAlpha > 0f) {
                clipRect(left = 0f, top = 0f, right = 1024f, bottom = lineY) {
                    drawPath(
                        path = smPath,
                        color = Color(0xFF33D69B).copy(alpha = lettersAlpha),
                    )
                }
                clipRect(left = 0f, top = lineY, right = 1024f, bottom = 1024f) {
                    drawPath(
                        path = smPath,
                        color = Color.White.copy(alpha = lettersAlpha),
                        style = Stroke(width = 9f),
                    )
                }
            }

            if (showScanLine) {
                drawRoundRect(
                    color = Color(0xFF33D69B),
                    topLeft = Offset(200f, lineY - 6f),
                    size = Size(624f, 12f),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                drawRoundRect(
                    color = Color(0xFFE8FFF5),
                    topLeft = Offset(236f, lineY - 2f),
                    size = Size(552f, 4f),
                    cornerRadius = CornerRadius(2f, 2f),
                )
            }

            val cornerOffset = 90f * (1f - cornersProgress.coerceIn(0f, 1f))
            val cornerStroke = Stroke(
                width = 40f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val cornerColor = Color.White.copy(alpha = cornersProgress.coerceIn(0f, 1f))
            if (cornersProgress > 0f) {
                translate(-cornerOffset, -cornerOffset) {
                    drawPath(tlCorner, color = cornerColor, style = cornerStroke)
                }
                translate(cornerOffset, -cornerOffset) {
                    drawPath(trCorner, color = cornerColor, style = cornerStroke)
                }
                translate(cornerOffset, cornerOffset) {
                    drawPath(brCorner, color = cornerColor, style = cornerStroke)
                }
                translate(-cornerOffset, cornerOffset) {
                    drawPath(blCorner, color = cornerColor, style = cornerStroke)
                }
            }
        }
    }
}

private const val SM_PATH_DATA =
    "M374.6,621.2Q348.9,621.2 325.0,614.8Q301.1,608.3 286.1,598.1L305.6,554.3" +
        "Q319.8,563.3 338.2,569.2Q356.6,575.0 374.9,575.0Q387.3,575.0 394.8,572.8" +
        "Q402.3,570.5 405.7,566.8Q409.1,563.0 409.1,557.9Q409.1,550.7 402.5,546.5" +
        "Q395.9,542.3 385.4,539.6Q374.9,536.9 362.2,534.2Q349.4,531.5 336.7,527.3" +
        "Q323.9,523.1 313.4,516.3Q302.9,509.6 296.4,498.7Q289.8,487.7 289.8,470.9" +
        "Q289.8,452.0 300.1,436.7Q310.4,421.4 331.1,412.1Q351.9,402.8 382.8,402.8" +
        "Q403.4,402.8 423.4,407.5Q443.4,412.1 458.9,421.1L440.6,465.2Q425.6,457.1 410.9,453.0" +
        "Q396.3,449.0 382.4,449.0Q370.1,449.0 362.6,451.5Q355.1,454.1 351.9,458.3" +
        "Q348.6,462.5 348.6,467.9Q348.6,474.8 355.0,478.9Q361.4,482.9 372.1,485.5" +
        "Q382.8,488.0 395.5,490.7Q408.3,493.4 421.0,497.5Q433.8,501.5 444.3,508.3" +
        "Q454.8,515.0 461.2,526.0Q467.6,536.9 467.6,553.4Q467.6,571.7 457.3,587.2" +
        "Q446.9,602.6 426.4,611.9Q405.9,621.2 374.6,621.2Z" +
        "M487.0,617.0L487.0,407.0L535.9,407.0L622.9,549.8L597.0,549.8L681.7,407.0" +
        "L730.5,407.0L731.2,617.0L676.5,617.0L676.0,490.1L685.2,490.1L622.0,596.3" +
        "L595.5,596.3L530.5,490.1L541.9,490.1L541.9,617.0L487.0,617.0Z"
