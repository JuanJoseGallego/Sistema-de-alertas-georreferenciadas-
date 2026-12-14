package com.example.ciudadanoapp.view.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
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
fun LoginScreen(
    authViewModel: AuthViewModel,
    onNavigateToRegister: () -> Unit,
    modifier: Modifier = Modifier,
    onLoginSuccess: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val loginState by authViewModel.loginState.collectAsState()
    val isLoading = loginState is AuthUiState.Loading

    LaunchedEffect(loginState) {
        if (loginState is AuthUiState.Success) {
            authViewModel.resetLoginState()
            onLoginSuccess()
        }
    }

    AuthScreenContainer(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Inicio de sesión",
                modifier = Modifier.fillMaxWidth(),
                color = AuthColors.TextPrimary,
                fontSize = AuthTypography.ScreenTitle,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(AuthDimens.TitleBottomSpacing))

            AuthLabeledField(
                label = "Correo electrónico",
                labelIcon = Icons.Outlined.Email,
                value = email,
                onValueChange = { email = it },
                placeholder = "usuario@correo.com",
                keyboardType = KeyboardType.Email
            )
            Spacer(modifier = Modifier.height(AuthDimens.FieldSpacing))

            AuthLabeledField(
                label = "Contraseña",
                labelIcon = Icons.Outlined.Lock,
                value = password,
                onValueChange = { password = it },
                placeholder = "Escribe tu contraseña",
                isPassword = true,
                showPassword = showPassword,
                onTogglePasswordVisibility = { showPassword = !showPassword },
                trailingIcon = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                keyboardType = KeyboardType.Password
            )
            Spacer(modifier = Modifier.height(16.dp))

            ForgotPasswordLink()
            Spacer(modifier = Modifier.height(8.dp))

            when (val state = loginState) {
                is AuthUiState.Loading -> {
                    Text(
                        text = "Iniciando sesión...",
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
                text = "Iniciar sesión",
                enabled = !isLoading,
                onClick = { authViewModel.login(email, password) }
            )
            Spacer(modifier = Modifier.height(AuthDimens.FieldSpacing))

            AuthSecondaryButton(
                text = "Crear cuenta",
                onClick = onNavigateToRegister
            )
        }
    }
}

@Composable
private fun ForgotPasswordLink() {
    val annotatedText = buildAnnotatedString {
        withStyle(SpanStyle(color = AuthColors.TextSecondary, fontSize = AuthTypography.Link)) {
            append("¿Olvidaste tu contraseña? ")
        }
        withStyle(
            SpanStyle(
                color = AuthColors.TextSecondary,
                fontSize = AuthTypography.Link,
                fontWeight = FontWeight.Bold
            )
        ) {
            append("Recuperar")
        }
    }

    ClickableText(
        text = annotatedText,
        modifier = Modifier.fillMaxWidth(),
        style = androidx.compose.ui.text.TextStyle(textAlign = TextAlign.Center),
        onClick = { /* UI only */ }
    )
}
