package com.jarvis.assistant.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
private fun FigmaStrokeIcon(data: String, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    val path = remember(data) { PathParser().parsePathString(data).toPath() }
    Canvas(modifier.size(size)) {
        drawPath(path, tint, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun HudGlobeIcon(tint: Color, modifier: Modifier = Modifier) = FigmaStrokeIcon(
    "M8 14C8.78793 14 9.56815 13.8448 10.2961 13.5433C11.0241 13.2417 11.6855 12.7998 12.2426 12.2426C12.7998 11.6855 13.2417 11.0241 13.5433 10.2961C13.8448 9.56815 14 8.78793 14 8M8 14C6.4087 14 4.88258 13.3679 3.75736 12.2426C2.63214 11.1174 2 9.5913 2 8M8 14C9.33333 12.6667 10 10.3333 10 8M8 14C6.66667 12.6667 6 10.3333 6 8M14 8C14 7.21207 13.8448 6.43185 13.5433 5.7039C13.2417 4.97595 12.7998 4.31451 12.2426 3.75736C11.6855 3.20021 11.0241 2.75825 10.2961 2.45672C9.56815 2.15519 8.78793 2 8 2M14 8H10M8 2C6.4087 2 4.88258 2.63214 3.75736 3.75736C2.63214 4.88258 2 6.4087 2 8M8 2C9.33333 3.33333 10 5.66667 10 8M8 2C6.66667 3.33333 6 5.66667 6 8M2 8H6M6 8H10",
    tint, 16.dp, modifier,
)

@Composable
fun HudDocumentIcon(tint: Color, modifier: Modifier = Modifier) = FigmaStrokeIcon(
    "M12 5.33333V4.66667L9.33333 2H4V14H12V5.33333ZM9.33333 2V5.33333H12M6 8.66667H10M6 11.3333H10",
    tint, 16.dp, modifier,
)

@Composable
fun HudSparkIcon(tint: Color, modifier: Modifier = Modifier) = FigmaStrokeIcon(
    "M8 1.33333L9.73333 6.26667L14.6667 8L9.73333 9.73333L8 14.6667L6.26667 9.73333L1.33333 8L6.26667 6.26667L8 1.33333Z",
    tint, 16.dp, modifier,
)

@Composable
fun HudWordmarkSparkIcon(tint: Color, modifier: Modifier = Modifier) = FigmaStrokeIcon(
    "M9.5 1.58333L11.5583 7.44167L17.4167 9.5L11.5583 11.5583L9.5 17.4167L7.44167 11.5583L1.58333 9.5L7.44167 7.44167L9.5 1.58333Z",
    tint, 19.dp, modifier,
)

@Composable
fun HudDownChevronIcon(tint: Color, modifier: Modifier = Modifier) = FigmaStrokeIcon(
    "M4 6L8 10L12 6", tint, 16.dp, modifier,
)

@Composable
fun HudArrowRightIcon(tint: Color, modifier: Modifier = Modifier) = FigmaStrokeIcon(
    "M2.33333 7H11.0833M7.58333 10.5L11.0833 7L7.58333 3.5", tint, 14.dp, modifier,
)

@Composable
fun HudVoiceWaveIcon(tint: Color, modifier: Modifier = Modifier) = FigmaStrokeIcon(
    "M2.25 8.25V9.75M5.25 6V12M9 2.25V15.75M12.75 5.25V12.75M15.75 8.25V9.75", tint, 18.dp, modifier,
)

@Composable
fun HudUpArrowIcon(tint: Color, modifier: Modifier = Modifier) = FigmaStrokeIcon(
    "M9 15V3M13.5 7.5L9 3L4.5 7.5", tint, 18.dp, modifier,
)

@Composable
fun HudHistoryIcon(tint: Color, modifier: Modifier = Modifier) = FigmaStrokeIcon(
    "M2.375 9.5C2.3704 11.1559 2.94268 12.7616 3.9935 14.0413C5.04432 15.321 6.50805 16.1948 8.13316 16.5125C9.75827 16.8301 11.4433 16.5718 12.8986 15.782C14.354 14.9921 15.4888 13.72 16.108 12.1843C16.7272 10.6486 16.7922 8.94514 16.2919 7.36669C15.7915 5.78824 14.757 4.43336 13.3661 3.53488C11.9751 2.63639 10.3147 2.25041 8.67014 2.44327C7.02554 2.63613 5.49947 3.39577 4.35417 4.59167L2.375 6.33333M6.33333 6.33333H2.375V2.375M9.5 5.54167V9.5L11.875 11.0833",
    tint, 19.dp, modifier,
)

@Composable
fun HudChatTabIcon(tint: Color, modifier: Modifier = Modifier) = FigmaStrokeIcon(
    "M15.8333 11.875C15.8333 12.5049 15.5831 13.109 15.1377 13.5544C14.6923 13.9998 14.0882 14.25 13.4583 14.25H7.125L3.16667 16.625V5.54167C3.16667 4.91178 3.41689 4.30769 3.86229 3.86229C4.30769 3.41689 4.91178 3.16667 5.54167 3.16667H13.4583C14.0882 3.16667 14.6923 3.41689 15.1377 3.86229C15.5831 4.30769 15.8333 4.91178 15.8333 5.54167V11.875Z",
    tint, 19.dp, modifier,
)
