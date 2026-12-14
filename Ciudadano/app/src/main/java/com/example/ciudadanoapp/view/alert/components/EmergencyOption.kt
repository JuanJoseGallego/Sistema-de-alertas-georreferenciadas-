package com.example.ciudadanoapp.view.alert.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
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
import com.example.ciudadanoapp.view.alert.EmergencyType

@Composable
fun EmergencyOption(
    emergency: EmergencyType,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val blue = Color(0xFF244295)
    val shape = RoundedCornerShape(16.dp)

    val containerColor by animateColorAsState(
        targetValue = if (selected) Color(0xFFEEF2FB) else Color.White,
        label = "emergencyContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) blue else Color(0xFFE3E6EF),
        label = "emergencyBorder"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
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
                vertical = 9.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {

        // Indicador de color de la emergencia
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(
                    color = emergency.color,
                    shape = RoundedCornerShape(11.dp)
                )
        )

        // Texto
        Text(
            text = emergency.name,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            color = Color(0xFF1A1C23),
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        // Indicador de selección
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