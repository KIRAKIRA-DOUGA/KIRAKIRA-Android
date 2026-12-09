package moe.kirakira.ui.components.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import moe.kirakira.ui.theme.elevationShadow

internal val ConnectedListShadowElevation = 2.dp

@Composable
internal fun ConnectedListGroup(
    modifier: Modifier = Modifier,
    clipContent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = connectedListItemShapes(0, 1).shape
    Column(
        modifier = modifier
            .fillMaxWidth()
            .elevationShadow(shape, ConnectedListShadowElevation)
            .then(if (clipContent) Modifier.clip(shape) else Modifier),
    ) {
        content()
    }
}

@Composable
internal fun connectedListItemShapes(index: Int, count: Int): ListItemShapes {
    val shape = ListItemDefaults.segmentedShapes(
        index = index,
        count = count,
        defaultShapes = ListItemDefaults.shapes(shape = RoundedCornerShape(0.dp)),
    ).shape
    return ListItemDefaults.shapes(
        shape = shape,
        selectedShape = shape,
        pressedShape = shape,
        focusedShape = shape,
        hoveredShape = shape,
        draggedShape = shape,
    )
}
