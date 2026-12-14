package com.example.ciudadanoapp.view.alert

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import com.example.ciudadanoapp.view.alert.components.AlertActionButton
import com.example.ciudadanoapp.view.alert.components.AlertHeader
import com.example.ciudadanoapp.view.alert.components.EmergencyOption
import com.example.ciudadanoapp.viewmodel.AlertSessionViewModel
import com.example.ciudadanoapp.viewmodel.AlertUiState
import kotlinx.coroutines.delay

private val ScreenBackground = Color(0xFFF5F6FA)
private val TextPrimary = Color(0xFF1A1C23)
private val TextSecondary = Color(0xFF4A4A4A)
private val ErrorColor = Color(0xFFC91519)
private val SuccessColor = Color(0xFF1B7A1B)
private val InfoColor = Color(0xFF244295)
private val InfoBackground = Color(0xFFEEF1FA)

// Tiempo que se muestra la confirmación antes de navegar a Detalles.
private const val SUCCESS_CONFIRMATION_MILLIS = 2000L

data class EmergencyType(
    val id: Int,
    val name: String,
    val color: Color
)

@Composable
fun EmergencySelectionScreen(
    alertSessionViewModel: AlertSessionViewModel,
    onSendAlert: (EmergencyType) -> Unit = {},
    onViewQuadrants: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedEmergencyId by rememberSaveable {
        mutableStateOf<Int?>(null)
    }

    val emergencyTypes = listOf(
        EmergencyType(
            id = 1,
            name = "Disparos / ataque armado",
            color = Color(0xFFC91519)
        ),
        EmergencyType(
            id = 2,
            name = "Robo / atraco",
            color = Color(0xFFF33232)
        ),
        EmergencyType(
            id = 3,
            name = "Robo de moto o vehículo",
            color = Color(0xFFF57717)
        ),
        EmergencyType(
            id = 4,
            name = "Riña o pelea",
            color = Color(0xFFFFAE00)
        ),
        EmergencyType(
            id = 5,
            name = "Escándalo / alteración del orden público",
            color = Color(0xFFFFD529)
        ),
        EmergencyType(
            id = 6,
            name = "Otra situación",
            color = Color(0xFFFFEF4A)
        )
    )

    val selectedEmergency = emergencyTypes.firstOrNull {
        it.id == selectedEmergencyId
    }

    val context = LocalContext.current
    val activity = context as? Activity
    val alertSendState by alertSessionViewModel.alertSendState.collectAsState()

    var pendingSendAfterPermission by rememberSaveable { mutableStateOf(false) }
    var didPromptInitialLocation by rememberSaveable { mutableStateOf(false) }
    var didRequestSystemPermission by rememberSaveable { mutableStateOf(false) }
    var showLocationRationale by rememberSaveable { mutableStateOf(false) }
    var showLocationDeniedPermanently by rememberSaveable { mutableStateOf(false) }
    var showLocationDisabled by rememberSaveable { mutableStateOf(false) }
    var locationDeniedMessage by rememberSaveable { mutableStateOf(false) }

    // Solo es true cuando el usuario pidió enviar la alerta. Evita navegar por
    // un estado Success viejo al volver a esta pantalla desde Detalles.
    var sendRequested by rememberSaveable { mutableStateOf(false) }

    // True mientras se muestra la confirmación de éxito, antes de navegar.
    var showSuccessConfirmation by rememberSaveable { mutableStateOf(false) }

    val isSending = alertSendState is AlertUiState.Loading
    val isBusy = isSending || showSuccessConfirmation

    fun startSend(emergency: EmergencyType) {
        sendRequested = true
        alertSessionViewModel.sendEmergencyAlert(emergency)
    }

    fun isPermissionPermanentlyDenied(): Boolean {
        if (activity == null || !didRequestSystemPermission) return false
        if (alertSessionViewModel.hasLocationPermission()) return false
        return !ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) && !ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        context.startActivity(intent)
    }

    fun openLocationSettings() {
        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grantedPermissions ->
        val granted = grantedPermissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grantedPermissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (granted) {
            locationDeniedMessage = false
            if (!alertSessionViewModel.isDeviceLocationEnabled()) {
                showLocationDisabled = true
            } else if (pendingSendAfterPermission) {
                selectedEmergency?.let { startSend(it) }
            }
        } else {
            locationDeniedMessage = true
            if (didPromptInitialLocation && isPermissionPermanentlyDenied()) {
                showLocationDeniedPermanently = true
            }
        }
        pendingSendAfterPermission = false
    }

    fun requestLocationPermission() {
        didRequestSystemPermission = true
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    LaunchedEffect(Unit) {
        if (didPromptInitialLocation) return@LaunchedEffect
        didPromptInitialLocation = true
        if (alertSessionViewModel.hasLocationPermission()) {
            if (!alertSessionViewModel.isDeviceLocationEnabled()) {
                showLocationDisabled = true
            }
        } else {
            showLocationRationale = true
        }
    }

    // Detecta que la alerta se creó correctamente y muestra la confirmación.
    // Solo reacciona si el usuario pidió este envío (sendRequested), así un
    // Success anterior no vuelve a disparar la confirmación.
    LaunchedEffect(alertSendState) {
        when (alertSendState) {
            is AlertUiState.Success -> {
                if (sendRequested) {
                    sendRequested = false
                    showSuccessConfirmation = true
                }
            }
            is AlertUiState.Error -> sendRequested = false
            else -> Unit
        }
    }

    // Mantiene la confirmación visible y después navega a Detalles UNA sola vez.
    // La clave es showSuccessConfirmation (no alertSendState): una recomposición
    // no reinicia el temporizador y, al apagar el estado antes de navegar, no
    // puede haber una segunda navegación.
    LaunchedEffect(showSuccessConfirmation) {
        if (!showSuccessConfirmation) return@LaunchedEffect
        delay(SUCCESS_CONFIRMATION_MILLIS)
        val emergency = alertSessionViewModel.selectedEmergency.value
        showSuccessConfirmation = false
        emergency?.let { onSendAlert(it) }
    }

    if (showLocationRationale) {
        AlertDialog(
            onDismissRequest = { showLocationRationale = false },
            title = { Text("Permiso de ubicación") },
            text = {
                Text("Se necesita tu ubicación para enviar una alerta georreferenciada a la Policía.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocationRationale = false
                        requestLocationPermission()
                    }
                ) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLocationRationale = false
                        locationDeniedMessage = true
                    }
                ) {
                    Text("Ahora no")
                }
            }
        )
    }

    if (showLocationDeniedPermanently) {
        AlertDialog(
            onDismissRequest = { showLocationDeniedPermanently = false },
            title = { Text("Ubicación deshabilitada") },
            text = {
                Text("El permiso de ubicación está bloqueado. Ábrelo en Ajustes para poder enviar una alerta georreferenciada.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocationDeniedPermanently = false
                        openAppSettings()
                    }
                ) {
                    Text("Abrir ajustes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationDeniedPermanently = false }) {
                    Text("Cerrar")
                }
            }
        )
    }

    if (showLocationDisabled) {
        AlertDialog(
            onDismissRequest = { showLocationDisabled = false },
            title = { Text("Activa la ubicación") },
            text = {
                Text("El permiso está concedido, pero la ubicación del dispositivo está desactivada. Actívala para enviar una alerta georreferenciada.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocationDisabled = false
                        openLocationSettings()
                    }
                ) {
                    Text("Activar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationDisabled = false }) {
                    Text("Cerrar")
                }
            }
        )
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = ScreenBackground
    ) {
        Box(modifier = Modifier.fillMaxSize()) {

            Column(
                modifier = Modifier.fillMaxSize()
            ) {

                // ----------------------------------------
                // HEADER COMPARTIDO (sin botón "Volver")
                // ----------------------------------------

                AlertHeader(
                    title = "Servicio de Comunicación",
                    onLogout = onLogout
                )

                // ----------------------------------------
                // CONTENIDO (desplazable en pantallas pequeñas)
                // ----------------------------------------

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 20.dp,
                            bottom = 16.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    Text(
                        text = "Seleccione el tipo de emergencia",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 4.dp,
                                end = 4.dp,
                                bottom = 4.dp
                            ),
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 21.sp
                    )

                    emergencyTypes.forEach { emergency ->

                        EmergencyOption(
                            emergency = emergency,
                            selected = selectedEmergencyId == emergency.id,
                            onClick = {
                                // Mientras se envía o se muestra la confirmación,
                                // la selección queda bloqueada
                                if (!isBusy) {
                                    selectedEmergencyId = emergency.id
                                    if (alertSendState is AlertUiState.Error) {
                                        alertSessionViewModel.resetAlertSendState()
                                    }
                                }
                            }
                        )
                    }

                }

                // ----------------------------------------
                // BOTONES (componente compartido AlertActionButton)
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

                        // Avisos siempre visibles, junto al botón (fuera del scroll)
                        if (locationDeniedMessage && !alertSessionViewModel.hasLocationPermission()) {
                            StatusBanner(
                                text = "Se necesita el permiso de ubicación para enviar una alerta georreferenciada.",
                                textColor = ErrorColor,
                                backgroundColor = Color(0xFFFDECEC)
                            )
                        }

                        (alertSendState as? AlertUiState.Error)?.let { error ->
                            StatusBanner(
                                text = "No se pudo enviar la alerta: ${error.message}",
                                textColor = ErrorColor,
                                backgroundColor = Color(0xFFFDECEC)
                            )
                        }

                        // Aviso de ubicación: informa antes de enviar y refleja el
                        // estado real (Loading) mientras se obtiene la ubicación y
                        // se hace la petición.
                        if (isSending) {
                            StatusBanner(
                                text = "Obteniendo tu ubicación y enviando la alerta...",
                                textColor = InfoColor,
                                backgroundColor = InfoBackground,
                                showProgress = true
                            )
                        } else {
                            StatusBanner(
                                text = "Al enviar la alerta, se compartirá tu ubicación actual.",
                                textColor = InfoColor,
                                backgroundColor = InfoBackground,
                                icon = Icons.Outlined.Place
                            )
                        }

                        AlertActionButton(
                            text = when (alertSendState) {
                                is AlertUiState.Loading -> "Enviando alerta..."
                                is AlertUiState.Error -> "Reintentar"
                                else -> "Enviar Alerta"
                            },
                            icon = Icons.Outlined.Send,
                            enabled = selectedEmergency != null,
                            loading = isSending,
                            containerColor = Color(0xFFE52327),
                            disabledContainerColor = Color(0xFFF0A3A5),
                            onClick = {
                                // Evita envíos simultáneos mientras hay uno en curso
                                // o se está mostrando la confirmación
                                if (isBusy) return@AlertActionButton

                                selectedEmergency?.let { emergency ->
                                    // La navegación no ocurre aquí: se hace en el
                                    // LaunchedEffect de la confirmación, después de
                                    // que el envío termina en Success.
                                    if (alertSessionViewModel.hasLocationPermission()) {
                                        if (!alertSessionViewModel.isDeviceLocationEnabled()) {
                                            showLocationDisabled = true
                                        } else {
                                            startSend(emergency)
                                        }
                                    } else if (isPermissionPermanentlyDenied()) {
                                        showLocationDeniedPermanently = true
                                    } else {
                                        pendingSendAfterPermission = true
                                        requestLocationPermission()
                                    }
                                }
                            }
                        )

                        AlertActionButton(
                            text = "Ver Cuadrantes",
                            icon = Icons.Outlined.Phone,
                            onClick = onViewQuadrants
                        )
                    }
                }
            }

            // ----------------------------------------
            // CONFIRMACIÓN DE ENVÍO EXITOSO
            // Se superpone a toda la pantalla (visible aunque la lista esté
            // desplazada) y consume los toques mientras dura.
            // ----------------------------------------

            if (showSuccessConfirmation) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SendSuccessConfirmation()
                }
            }
        }
    }
}

/*
 * Confirmación grande de alerta creada. Replica el estilo de
 * AlertConfirmationCard (colores, borde y forma) en tamaño ampliado y con
 * los textos propios de esta pantalla. Solo afirma que la alerta fue
 * enviada y que se incluyó la ubicación; no promete recepción ni atención.
 */
@Composable
private fun SendSuccessConfirmation() {
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = Color(0xFFF0FFF7), shape = shape)
            .border(width = 1.dp, color = Color(0xFFA5EAC5), shape = shape)
            .padding(
                horizontal = 20.dp,
                vertical = 28.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = Color(0xFF00A65A),
            modifier = Modifier.size(64.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "¡Alerta enviada correctamente!",
            color = Color(0xFF007B45),
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Tu ubicación actual fue incluida en la alerta.",
            color = Color(0xFF009653),
            fontSize = 15.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center
        )
    }
}

/*
 * Mensaje de estado (error / info / cargando) con fondo suave.
 * Puede mostrar un ícono opcional o un indicador de progreso.
 */
@Composable
private fun StatusBanner(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    showProgress: Boolean = false,
    icon: ImageVector? = null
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
        if (showProgress) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = Color(0xFF244295)
            )
            Spacer(modifier = Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = textColor
            )
            Spacer(modifier = Modifier.width(10.dp))
        }

        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium
        )
    }
}