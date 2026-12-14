
package com.example.ciudadanoapp.view.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ciudadanoapp.view.auth.components.AuthLabeledField
import com.example.ciudadanoapp.view.auth.components.AuthPrimaryButton
import com.example.ciudadanoapp.view.auth.components.AuthScreenContainer
import com.example.ciudadanoapp.view.auth.components.AuthSecondaryButton
import com.example.ciudadanoapp.view.auth.theme.AuthColors
import com.example.ciudadanoapp.view.auth.theme.AuthDimens
import com.example.ciudadanoapp.view.auth.theme.AuthTypography
import com.example.ciudadanoapp.viewmodel.AuthUiState
import com.example.ciudadanoapp.viewmodel.AuthViewModel

@Composable
fun RegisterScreen(
    authViewModel: AuthViewModel,
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var documentNumber by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    var showPassword by rememberSaveable { mutableStateOf(false) }
    val registerState by authViewModel.registerState.collectAsState()
    val isLoading = registerState is AuthUiState.Loading

    LaunchedEffect(registerState) {
        if (registerState is AuthUiState.Success) {
            authViewModel.resetRegisterState()
            onNavigateToLogin()
        }
    }

    AuthScreenContainer(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Crear cuenta",
                modifier = Modifier.fillMaxWidth(),
                color = AuthColors.TextPrimary,
                fontSize = AuthTypography.ScreenTitle,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(
                modifier = Modifier.height(
                    AuthDimens.TitleBottomSpacing
                )
            )

            AuthLabeledField(
                label = "Nombre",
                labelIcon = Icons.Outlined.Person,
                value = name,
                onValueChange = { name = it },
                placeholder = "Escribe tu nombre",
                keyboardType = KeyboardType.Text
            )

            Spacer(
                modifier = Modifier.height(
                    AuthDimens.FieldSpacing
                )
            )

            AuthLabeledField(
                label = "Apellido",
                labelIcon = Icons.Outlined.Person,
                value = lastName,
                onValueChange = { lastName = it },
                placeholder = "Escribe tu apellido",
                keyboardType = KeyboardType.Text
            )

            Spacer(
                modifier = Modifier.height(
                    AuthDimens.FieldSpacing
                )
            )

            AuthLabeledField(
                label = "Número de cédula",
                labelIcon = Icons.Outlined.Badge,
                value = documentNumber,
                onValueChange = { documentNumber = it },
                placeholder = "Escribe tu número de cédula",
                keyboardType = KeyboardType.Number
            )

            Spacer(
                modifier = Modifier.height(
                    AuthDimens.FieldSpacing
                )
            )

            AuthLabeledField(
                label = "Correo electrónico",
                labelIcon = Icons.Outlined.Email,
                value = email,
                onValueChange = { email = it },
                placeholder = "ejemplo@correo.com",
                keyboardType = KeyboardType.Email
            )

            Spacer(
                modifier = Modifier.height(
                    AuthDimens.FieldSpacing
                )
            )

            AuthLabeledField(
                label = "Teléfono",
                labelIcon = Icons.Outlined.Phone,
                value = phone,
                onValueChange = { phone = it },
                placeholder = "300 123 12 31",
                keyboardType = KeyboardType.Phone
            )

            Spacer(
                modifier = Modifier.height(
                    AuthDimens.FieldSpacing
                )
            )

            AuthLabeledField(
                label = "Contraseña",
                labelIcon = Icons.Outlined.Lock,
                value = password,
                onValueChange = { password = it },
                placeholder = "Escribe tu contraseña",
                isPassword = true,
                showPassword = showPassword,
                onTogglePasswordVisibility = {
                    showPassword = !showPassword
                },
                trailingIcon = if (showPassword) {
                    Icons.Outlined.VisibilityOff
                } else {
                    Icons.Outlined.Visibility
                },
                keyboardType = KeyboardType.Password
            )
            Spacer(
                modifier = Modifier.height(
                    AuthDimens.FieldSpacing
                )
            )

            AuthLabeledField(
                label = "Confirmar contraseña",
                labelIcon = Icons.Outlined.Lock,
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                placeholder = "Repite tu contraseña",
                isPassword = true,
                showPassword = showPassword,
                onTogglePasswordVisibility = {
                    showPassword = !showPassword
                },
                trailingIcon = if (showPassword) {
                    Icons.Outlined.VisibilityOff
                } else {
                    Icons.Outlined.Visibility
                },
                keyboardType = KeyboardType.Password
            )


            Spacer(
                modifier = Modifier.height(8.dp)
            )

            when (val state = registerState) {
                is AuthUiState.Loading -> {
                    Text(
                        text = "Creando cuenta...",
                        modifier = Modifier.fillMaxWidth(),
                        color = AuthColors.TextSecondary,
                        fontSize = AuthTypography.Link,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                is AuthUiState.Error -> {
                    Text(
                        text = state.message,
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFFC91519),
                        fontSize = AuthTypography.Link,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                else -> Unit
            }

            AuthPrimaryButton(
                text = "Crear cuenta",
                enabled = !isLoading,
                onClick = {
                    authViewModel.register(
                        name = name,
                        lastName = lastName,
                        cedula = documentNumber,
                        email = email,
                        phone = phone,
                        password = password,
                        confirmPassword = confirmPassword
                    )
                }
            )

            Spacer(
                modifier = Modifier.height(
                    AuthDimens.FieldSpacing
                )
            )

            AuthSecondaryButton(
                text = "Ya tengo cuenta",
                onClick = onNavigateToLogin
            )
        }
    }
}
