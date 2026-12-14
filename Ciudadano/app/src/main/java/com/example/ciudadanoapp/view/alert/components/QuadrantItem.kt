package com.example.ciudadanoapp.view.alert.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ciudadanoapp.model.Quadrant

@Composable
fun QuadrantItem(
    quadrant: Quadrant,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {

    val blue = Color(0xFF244295)
    val shape = RoundedCornerShape(16.dp)

    val containerColor by animateColorAsState(
        targetValue = if (selected) Color(0xFFEEF2FB) else Color.White,
        label = "quadrantContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) blue else Color(0xFFE3E6EF),
        label = "quadrantBorder"
    )
    val iconBoxColor by animateColorAsState(
        targetValue = if (selected) blue else Color(0xFFE6EBF7),
        label = "quadrantIconBox"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) Color.White else blue,
        label = "quadrantIconTint"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(shape)
            .background(containerColor, shape)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(
                horizontal = 14.dp,
                vertical = 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {

        // ----------------------------------------
        // ICONO DE UBICACIÓN
        // ----------------------------------------

        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    color = iconBoxColor,
                    shape = RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {

            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = iconTint
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        // ----------------------------------------
        // NOMBRE + TELÉFONO
        // ----------------------------------------

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {

            Text(
                text = quadrant.name,
                color = Color(0xFF1A1C23),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Phone,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = blue
                )

                Spacer(modifier = Modifier.width(5.dp))

                Text(
                    text = quadrant.phone,
                    color = blue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // ----------------------------------------
        // INDICADOR DE SELECCIÓN
        // ----------------------------------------

        if (selected) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Seleccionado",
                modifier = Modifier.size(24.dp),
                tint = blue
            )
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .border(
                        width = 1.5.dp,
                        color = Color(0xFFC3C8D6),
                        shape = CircleShape
                    )
            )
        }
    }
}