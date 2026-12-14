package com.example.ciudadanoapp.view.alert

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ciudadanoapp.model.Quadrant
import com.example.ciudadanoapp.view.alert.components.AlertActionButton
import com.example.ciudadanoapp.view.alert.components.AlertHeader
import com.example.ciudadanoapp.view.alert.components.QuadrantItem
import com.example.ciudadanoapp.viewmodel.QuadrantsViewModel

private val PrimaryBlue = Color(0xFF244295)
private val ScreenBackground = Color(0xFFF5F6FA)
private val TextPrimary = Color(0xFF1A1C23)
private val TextSecondary = Color(0xFF5B6070)

@Composable
fun QuadrantsScreen(
    onBack: () -> Unit = {},
    onLogout: () -> Unit = {},
    onCallQuadrant: (Quadrant) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: QuadrantsViewModel = viewModel()
) {

    /*
     * Datos que vienen del backend (Somee) a través del ViewModel.
     * Ya llegan ordenados alfabéticamente por "name".
     * Esta es la lista COMPLETA (sin filtrar).
     */
    val sortedQuadrants by viewModel.quadrants.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    /*
     * Búsqueda: texto escrito y lista ya filtrada por el ViewModel.
     */
    val searchQuery by viewModel.searchQuery.collectAsState()
    val filteredQuadrants by viewModel.filteredQuadrants.collectAsState()

    /*
     * Barrios frecuentes y resultados agrupados por letra (ViewModel).
     */
    val frequentQuadrants by viewModel.frequentQuadrants.collectAsState()
    val groupedQuadrants by viewModel.groupedQuadrants.collectAsState()

    /*
     * ID del cuadrante seleccionado.
     */
    var selectedQuadrantId by rememberSaveable {
        mutableStateOf<Int?>(null)
    }

    /*
     * Obtenemos el objeto completo seleccionado.
     * Se busca en la lista completa para que la selección no se pierda
     * si el filtro oculta temporalmente ese barrio.
     */
    val selectedQuadrant = sortedQuadrants.firstOrNull {
        it.id == selectedQuadrantId
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = ScreenBackground
    ) {

        Column(
            modifier = Modifier.fillMaxSize()
        ) {

            // ----------------------------------------
            // HEADER
            // ----------------------------------------

            AlertHeader(
                title = "Cuadrantes en Tuluá",
                onBack = onBack,
                onLogout = onLogout
            )

            // ----------------------------------------
            // TEXTO SUPERIOR
            // ----------------------------------------

            Text(
                text = "Seleccione su cuadrante",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = 22.dp,
                        bottom = 12.dp
                    ),
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )

            // ----------------------------------------
            // BARRA DE BÚSQUEDA
            // Solo se muestra cuando ya hay cuadrantes cargados.
            // ----------------------------------------

            if (!isLoading && errorMessage == null && sortedQuadrants.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = 12.dp
                        ),
                    placeholder = {
                        Text(
                            text = "Buscar barrio...",
                            color = TextSecondary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = PrimaryBlue
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = PrimaryBlue,
                        unfocusedBorderColor = Color(0xFFD5D9E4),
                        cursorColor = PrimaryBlue,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            }

            // ----------------------------------------
            // LISTA DE CUADRANTES / ESTADOS
            // ----------------------------------------

            when {

                isLoading -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = PrimaryBlue)
                    }
                }

                errorMessage != null -> {
                    StateMessage(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(28.dp)
                            )
                        },
                        text = "No se pudieron cargar los cuadrantes. Intenta de nuevo.",
                        modifier = Modifier.weight(1f)
                    )
                }

                // No existen cuadrantes en los datos
                sortedQuadrants.isEmpty() -> {
                    StateMessage(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(28.dp)
                            )
                        },
                        text = "No hay cuadrantes disponibles por el momento.",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Existen cuadrantes, pero ninguno coincide con la búsqueda
                filteredQuadrants.isEmpty() -> {
                    StateMessage(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(28.dp)
                            )
                        },
                        text = "No se encontraron barrios.",
                        modifier = Modifier.weight(1f)
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 2.dp,
                            bottom = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {

                        // ----------------------------
                        // BARRIOS FRECUENTES
                        // (solo si hay datos y no se está buscando)
                        // ----------------------------

                        if (frequentQuadrants.isNotEmpty()) {

                            item(key = "header_frequent") {
                                SectionHeader(
                                    title = "Barrios frecuentes",
                                    showStar = true
                                )
                            }

                            items(
                                items = frequentQuadrants,
                                key = { "frequent_${it.id}" }
                            ) { quadrant ->

                                QuadrantItem(
                                    quadrant = quadrant,
                                    selected = quadrant.id == selectedQuadrantId,
                                    onClick = {
                                        selectedQuadrantId = quadrant.id
                                    }
                                )
                            }
                        }

                        // ----------------------------
                        // GRUPOS POR LETRA
                        // ----------------------------

                        groupedQuadrants.forEach { (letter, quadrantsInGroup) ->

                            item(key = "header_$letter") {
                                SectionHeader(title = letter.toString())
                            }

                            items(
                                items = quadrantsInGroup,
                                key = { "quadrant_${it.id}" }
                            ) { quadrant ->

                                QuadrantItem(
                                    quadrant = quadrant,
                                    selected = quadrant.id == selectedQuadrantId,
                                    onClick = {
                                        selectedQuadrantId = quadrant.id
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ----------------------------------------
            // BOTÓN LLAMAR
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
                        .navigationBarsPadding()
                ) {

                    AlertActionButton(
                        text = "Llamar",
                        icon = Icons.Outlined.Phone,
                        enabled = selectedQuadrant != null,
                        onClick = {
                            selectedQuadrant?.let {
                                onCallQuadrant(it)
                            }
                        }
                    )
                }
            }
        }
    }
}

/*
 * Encabezado de sección: "Barrios frecuentes" (con estrella) o una letra.
 */
@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    showStar: Boolean = false
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFE6EBF7)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 14.dp,
                vertical = 10.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showStar) {
                Icon(
                    imageVector = Icons.Outlined.Star,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/*
 * Mensaje centrado para los estados de error / lista vacía.
 */
@Composable
private fun StateMessage(
    icon: @Composable () -> Unit,
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(Color(0xFFE6EBF7), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }

            Text(
                text = text,
                color = TextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}