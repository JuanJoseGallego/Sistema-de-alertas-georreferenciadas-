package com.example.ciudadanoapp.view.alert

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ciudadanoapp.model.AlertDetails
import com.example.ciudadanoapp.view.alert.components.AlertActionButton
import com.example.ciudadanoapp.view.alert.components.AlertConfirmationCard
import com.example.ciudadanoapp.view.alert.components.AlertHeader
import com.example.ciudadanoapp.view.alert.components.AlertSegmentedOption
import com.example.ciudadanoapp.view.alert.components.AlertTextField
import com.example.ciudadanoapp.viewmodel.AlertSessionViewModel
import com.example.ciudadanoapp.viewmodel.AlertUiState

private val ScreenBackground = Color(0xFFF5F6FA)
private val ErrorColor = Color(0xFFC91519)
private val SuccessColor = Color(0xFF1B7A1B)

@Composable
fun AlertDetailsScreen(
    alertSessionViewModel: AlertSessionViewModel,
    onBack: () -> Unit = {},
    onLogout: () -> Unit = {},
    onSendData: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // ----------------------------------------
    // ESTADOS DE LA PANTALLA
    // ----------------------------------------

    // Campo vacío: se muestra el ejemplo como placeholder.
    var address by rememberSaveable {
        mutableStateOf("")
    }

    // null = ninguna opción seleccionada todavía.
    var injured by rememberSaveable {
        mutableStateOf<Boolean?>(null)
    }

    var happeningNow by rememberSaveable {
        mutableStateOf<Boolean?>(null)
    }

    var affectedPerson by rememberSaveable {
        mutableStateOf<Boolean?>(null)
    }

    var additionalInformation by rememberSaveable {
        mutableStateOf("")
    }

    // ----------------------------------------
    // ENVÍO DE DATOS ADICIONALES (agrega, no reemplaza)
    // ----------------------------------------

    val detailsSendState by alertSessionViewModel.detailsSendState.collectAsState()

    LaunchedEffect(detailsSendState) {
        if (detailsSendState is AlertUiState.Success) {
            onSendData()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
    ) {

        // ----------------------------------------
        // HEADER
        // ----------------------------------------

        AlertHeader(
            onBack = onBack,
            onLogout = onLogout
        )

        // ----------------------------------------
        // CONTENIDO
        // ----------------------------------------

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 20.dp,
                    bottom = 20.dp
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // ----------------------------------------
            // MENSAJE DE CONFIRMACIÓN
            // ----------------------------------------

            AlertConfirmationCard()

            // ----------------------------------------
            // DIRECCIÓN DEL INCIDENTE
            // ----------------------------------------

            AlertTextField(
                label = "Dirección del incidente",
                value = address,
                onValueChange = {
                    address = it
                },
                placeholder = "Ej: Calle 32 # 35 - 70",
                leadingIcon = true
            )

            // ----------------------------------------
            // PERSONAS LESIONADAS
            // ----------------------------------------

            AlertSegmentedOption(
                label = "¿Hay personas lesionadas?",
                firstText = "Sí",
                secondText = "No",
                selectedFirst = injured,
                onFirstSelected = {
                    injured = true
                },
                onSecondSelected = {
                    injured = false
                }
            )

            // ----------------------------------------
            // ¿ESTÁ OCURRIENDO AHORA?
            // ----------------------------------------

            AlertSegmentedOption(
                label = "¿Está ocurriendo ahora?",
                firstText = "Sí, ahora",
                secondText = "Acaba de ocurrir",
                selectedFirst = happeningNow,
                onFirstSelected = {
                    happeningNow = true
                },
                onSecondSelected = {
                    happeningNow = false
                }
            )

            // ----------------------------------------
            // PERSONA AFECTADA
            // ----------------------------------------

            AlertSegmentedOption(
                label = "¿Es usted la persona afectada?",
                firstText = "Sí",
                secondText = "No",
                selectedFirst = affectedPerson,
                onFirstSelected = {
                    affectedPerson = true
                },
                onSecondSelected = {
                    affectedPerson = false
                }
            )

            // ----------------------------------------
            // INFORMACIÓN ADICIONAL
            // ----------------------------------------

            AlertTextField(
                label = "Información adicional",
                value = additionalInformation,
                onValueChange = {
                    additionalInformation = it
                },
                placeholder = "Escriba aquí detalles adicionales sobre el incidente...",
                singleLine = false,
                minHeight = 96.dp
            )
        }

        // ----------------------------------------
        // ESTADO DEL ENVÍO + BOTÓN INFERIOR
        // El estado se muestra junto al botón para que siempre sea visible.
        // ----------------------------------------

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 16.dp,
                        vertical = 12.dp
                    )
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                when (detailsSendState) {
                    is AlertUiState.Error -> {
                        StatusBanner(
                            text = (detailsSendState as AlertUiState.Error).message,
                            textColor = ErrorColor,
                            backgroundColor = Color(0xFFFDECEC)
                        )
                    }
                    is AlertUiState.Success -> {
                        StatusBanner(
                            text = "Datos agregados correctamente",
                            textColor = SuccessColor,
                            backgroundColor = Color(0xFFE9F6E9)
                        )
                    }
                    else -> Unit
                }

                AlertActionButton(
                    text = when (detailsSendState) {
                        is AlertUiState.Loading -> "Agregando datos..."
                        is AlertUiState.Error -> "Reintentar"
                        else -> "Enviar datos"
                    },
                    icon = Icons.Outlined.Send,
                    loading = detailsSendState is AlertUiState.Loading,
                    onClick = {
                        // Las preguntas sin responder viajan como null y
                        // no se muestran al policía.
                        val details = AlertDetails(
                            address = address,
                            injured = injured,
                            happeningNow = happeningNow,
                            affectedPerson = affectedPerson,
                            additionalInformation = additionalInformation
                        )
                        alertSessionViewModel.sendAdditionalDetails(details)
                    }
                )
            }
        }
    }
}

/*
 * Mensaje de estado (error / éxito) con fondo suave.
 */
@Composable
private fun StatusBanner(
    text: String,
    textColor: Color,
    backgroundColor: Color
) {
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor, shape)
            .padding(
                horizontal = 14.dp,
                vertical = 12.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium
        )
    }
}