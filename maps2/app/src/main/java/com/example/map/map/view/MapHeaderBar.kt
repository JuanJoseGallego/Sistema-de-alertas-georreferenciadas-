
package com.example.map.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun MapHeaderBar(
    hasZone: Boolean,
    onLimitarZonaClick: () -> Unit,
    onLimpiarZonaClick: () -> Unit
) {
    val menuExpanded = remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxWidth()
    ) {
        EmergencyHeader(
            onMenuClick = {
                menuExpanded.value = true
            }
        )

        // Ancla el menú a la zona derecha del encabezado,
        // cerca del botón que lo abre.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(
                    top = 48.dp,
                    end = 8.dp
                )
        ) {
            DropdownMenu(
                expanded = menuExpanded.value,
                onDismissRequest = {
                    menuExpanded.value = false
                }
            ) {
                DropdownMenuItem(
                    text = {
                        Text("Limitar zona")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null
                        )
                    },
                    onClick = {
                        menuExpanded.value = false
                        onLimitarZonaClick()
                    }
                )

                if (hasZone) {
                    DropdownMenuItem(
                        text = {
                            Text("Limpiar zona")
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuExpanded.value = false
                            onLimpiarZonaClick()
                        }
                    )
                }
            }
        }
    }
}
