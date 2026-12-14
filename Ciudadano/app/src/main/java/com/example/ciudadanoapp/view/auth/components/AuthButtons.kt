package com.example.ciudadanoapp.view.auth.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ciudadanoapp.view.auth.theme.AuthColors
import com.example.ciudadanoapp.view.auth.theme.AuthDimens
import com.example.ciudadanoapp.view.auth.theme.AuthTypography

@Composable
fun AuthPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(AuthDimens.ButtonHeight)
            .background(AuthColors.PrimaryButtonGradient, RoundedCornerShape(AuthDimens.FieldCornerRadius))
            .border(
                width = AuthDimens.BorderWidth,
                color = AuthColors.BlueBorderDark,
                shape = RoundedCornerShape(AuthDimens.FieldCornerRadius)
            ),
        shape = RoundedCornerShape(AuthDimens.FieldCornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = AuthColors.White
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
    ) {
        Text(
            text = text,
            fontSize = AuthTypography.Button,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun AuthSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(AuthDimens.ButtonHeight)
            .border(
                width = AuthDimens.BorderWidth,
                color = AuthColors.BlueDark,
                shape = RoundedCornerShape(AuthDimens.FieldCornerRadius)
            ),
        shape = RoundedCornerShape(AuthDimens.FieldCornerRadius),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = AuthColors.White,
            contentColor = AuthColors.BlueDark
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Text(
            text = text,
            fontSize = AuthTypography.Button,
            fontWeight = FontWeight.SemiBold
        )
    }
}
