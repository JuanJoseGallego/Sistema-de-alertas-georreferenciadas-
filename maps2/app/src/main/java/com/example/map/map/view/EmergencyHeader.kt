
package com.example.map.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PoliceBlue = Color(0xFF244295)
private val PoliceYellow = Color(0xFFFFD000)

@Composable
fun EmergencyHeader(
    onMenuClick: () -> Unit = {}
) {
    val headerShape = RoundedCornerShape(
        bottomStart = 20.dp,
        bottomEnd = 20.dp
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = headerShape
            )
            .background(
                color = PoliceBlue,
                shape = headerShape
            )
            .padding(
                top = 8.dp,
                bottom = 14.dp
            )
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                PoliceShield(
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "POLICÍA NACIONAL",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "Servicio de Comunicación",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onMenuClick,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Menú de zona",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun PoliceShield(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val shield = Path().apply {
            moveTo(size.width * 0.5f, size.height * 0.05f)
            lineTo(size.width * 0.9f, size.height * 0.2f)
            lineTo(size.width * 0.84f, size.height * 0.61f)
            quadraticTo(
                size.width * 0.76f,
                size.height * 0.83f,
                size.width * 0.5f,
                size.height * 0.97f
            )
            quadraticTo(
                size.width * 0.24f,
                size.height * 0.83f,
                size.width * 0.16f,
                size.height * 0.61f
            )
            lineTo(size.width * 0.1f, size.height * 0.2f)
            close()
        }

        drawPath(
            path = shield,
            color = PoliceYellow,
            style = Stroke(width = size.minDimension * 0.09f)
        )

        drawLine(
            color = PoliceYellow,
            start = Offset(size.width * 0.3f, size.height * 0.43f),
            end = Offset(size.width * 0.7f, size.height * 0.43f),
            strokeWidth = size.minDimension * 0.07f
        )

        drawLine(
            color = PoliceYellow,
            start = Offset(size.width * 0.5f, size.height * 0.28f),
            end = Offset(size.width * 0.5f, size.height * 0.69f),
            strokeWidth = size.minDimension * 0.07f
        )
    }
}
