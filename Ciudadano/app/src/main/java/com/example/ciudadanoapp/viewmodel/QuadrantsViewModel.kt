package com.example.ciudadanoapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ciudadanoapp.model.Quadrant
import com.example.ciudadanoapp.repository.LocationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer

class QuadrantsViewModel(
    private val repository: LocationRepository = LocationRepository()
) : ViewModel() {

    /*
     * IDs de los barrios frecuentes.
     *
     * LIMITACIÓN: hoy no existe ningún dato en el proyecto que indique
     * cuáles son los barrios más usados, por eso la lista está vacía.
     * Mientras esté vacía, la sección "Barrios frecuentes" no se muestra.
     * Cuando se defina un criterio real, basta con poner aquí los IDs
     * reales de los cuadrantes (máximo 5 se muestran), por ejemplo:
     * listOf(12, 7, 3)
     */
    private val frequentQuadrantIds: List<Int> = emptyList()

    /*
     * Lista de cuadrantes, ya ordenada alfabéticamente por "name".
     * El orden en el que llegue el JSON de Somee no importa.
     */
    private val _quadrants = MutableStateFlow<List<Quadrant>>(emptyList())
    val quadrants: StateFlow<List<Quadrant>> = _quadrants.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    /*
     * Texto que el usuario está escribiendo en la barra de búsqueda.
     */
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /*
     * Cuadrantes filtrados por el texto de búsqueda.
     * - Búsqueda por coincidencia contenida (contains).
     * - Ignora mayúsculas/minúsculas y tildes.
     * - Si la búsqueda está vacía, devuelve la lista completa.
     * - Conserva el orden alfabético de "quadrants".
     */
    val filteredQuadrants: StateFlow<List<Quadrant>> =
        combine(_quadrants, _searchQuery) { list, query ->
            val normalizedQuery = normalize(query)

            if (normalizedQuery.isEmpty()) {
                list
            } else {
                list.filter { normalize(it.name).contains(normalizedQuery) }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /*
     * Barrios frecuentes (máximo 5), tomados de los datos reales.
     * Solo se incluyen los IDs de "frequentQuadrantIds" que existan
     * en la lista cargada. Se ocultan mientras el usuario busca.
     */
    val frequentQuadrants: StateFlow<List<Quadrant>> =
        combine(_quadrants, _searchQuery) { list, query ->
            if (normalize(query).isNotEmpty()) {
                emptyList()
            } else {
                frequentQuadrantIds
                    .mapNotNull { id -> list.firstOrNull { it.id == id } }
                    .take(5)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /*
     * Resultados (filtrados) agrupados por la primera letra del nombre.
     * La letra se calcula sin tilde y en mayúscula (Álamos -> A).
     * Los grupos se ordenan por letra; dentro de cada grupo se conserva
     * el orden alfabético existente.
     */
    val groupedQuadrants: StateFlow<List<Pair<Char, List<Quadrant>>>> =
        filteredQuadrants
            .map { list ->
                list
                    .groupBy { quadrant ->
                        normalize(quadrant.name).firstOrNull()?.uppercaseChar() ?: '#'
                    }
                    .toList()
                    .sortedBy { it.first }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    init {
        loadQuadrants()
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun loadQuadrants() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null

            repository.getQuadrants()
                .onSuccess { result ->
                    _quadrants.value = result.sortedBy { it.name.lowercase() }
                }
                .onFailure { error ->
                    _errorMessage.value = error.message ?: "No se pudieron cargar los cuadrantes."
                }

            _isLoading.value = false
        }
    }

    /*
     * Pasa a minúsculas, quita espacios en los extremos y elimina las tildes
     * (á->a, é->e, í->i, ó->o, ú->u, ü->u).
     */
    private fun normalize(text: String): String {
        return Normalizer
            .normalize(text.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }
}