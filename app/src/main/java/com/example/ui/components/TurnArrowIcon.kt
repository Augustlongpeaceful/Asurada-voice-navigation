package com.example.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.TurnType

@Composable
fun TurnArrowIcon(
    turnType: TurnType,
    tint: Color = Color.White,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val vector = when (turnType) {
        TurnType.STRAIGHT -> Icons.Rounded.Straight
        TurnType.LEFT -> Icons.Rounded.TurnLeft
        TurnType.RIGHT -> Icons.Rounded.TurnRight
        TurnType.SLIGHT_LEFT -> Icons.Rounded.TurnSlightLeft
        TurnType.SLIGHT_RIGHT -> Icons.Rounded.TurnSlightRight
        TurnType.U_TURN -> Icons.Rounded.UTurnLeft
        TurnType.MERGE_LEFT, TurnType.MERGE_RIGHT -> Icons.AutoMirrored.Rounded.MergeType
        TurnType.EXIT_RIGHT -> Icons.Rounded.TurnSlightRight
        TurnType.ARRIVE -> Icons.Rounded.Flag
    }

    Icon(
        imageVector = vector,
        contentDescription = stringResource(R.string.content_desc_turn_arrow) + " " + turnType.label,
        tint = tint,
        modifier = modifier.size(size),
    )
}
