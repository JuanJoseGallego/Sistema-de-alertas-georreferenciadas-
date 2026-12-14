package com.example.ciudadanoapp.view.auth.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ciudadanoapp.view.auth.theme.AuthColors
import com.example.ciudadanoapp.view.auth.theme.AuthDimens
import com.example.ciudadanoapp.view.auth.theme.AuthTypography

@Composable
fun AuthLabeledField(
    label: String,
    labelIcon: ImageVector,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    showPassword: Boolean = false,
    onTogglePasswordVisibility: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    trailingIcon: ImageVector? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = labelIcon,
                contentDescription = null,
                modifier = Modifier.size(AuthDimens.LabelIconSize),
                tint = AuthColors.AccentCyan
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = label,
                color = AuthColors.TextPrimary,
                fontSize = AuthTypography.Label,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(AuthDimens.FieldHeight)
                .background(AuthColors.InputBackground, RoundedCornerShape(AuthDimens.FieldCornerRadius))
                .border(
                    width = AuthDimens.BorderWidth,
                    color = AuthColors.AccentCyan,
                    shape = RoundedCornerShape(AuthDimens.FieldCornerRadius)
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = if (isPassword && trailingIcon != null) 40.dp else 0.dp),
                textStyle = TextStyle(
                    color = AuthColors.TextPrimary,
                    fontSize = AuthTypography.Input
                ),
                singleLine = true,
                cursorBrush = SolidColor(AuthColors.AccentCyan),
                visualTransformation = if (isPassword && !showPassword) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = AuthColors.Placeholder,
                                fontSize = AuthTypography.Input
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (isPassword && trailingIcon != null && onTogglePasswordVisibility != null) {
                IconButton(
                    onClick = onTogglePasswordVisibility,
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = if (showPassword) "Ocultar contraseña" else "Mostrar contraseña",
                        modifier = Modifier.size(20.dp),
                        tint = AuthColors.AccentCyan
                    )
                }
            }
        }
    }
}
