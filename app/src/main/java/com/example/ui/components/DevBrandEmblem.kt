package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalDevThemeExtras

@Composable
fun DevBrandEmblem(
    size: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = size * 0.25f,
    borderColor: Color = LocalDevThemeExtras.current.borderHairline,
    borderWidth: Dp = 1.dp,
    shadowElevation: Dp = 0.dp,
    spotColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
    ambientColor: Color = Color.Black
) {
    val shape = RoundedCornerShape(cornerRadius)
    val shadowModifier = if (shadowElevation > 0.dp) {
        Modifier.shadow(
            elevation = shadowElevation,
            shape = shape,
            spotColor = spotColor,
            ambientColor = ambientColor
        )
    } else {
        Modifier
    }

    Image(
        painter = painterResource(id = R.drawable.img_dev_icon_clean),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .then(shadowModifier)
            .clip(shape)
            .border(borderWidth, borderColor, shape)
    )
}
