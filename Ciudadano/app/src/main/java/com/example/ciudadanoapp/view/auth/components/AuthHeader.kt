package com.example.ciudadanoapp.view.auth.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ciudadanoapp.view.auth.theme.AuthColors
import com.example.ciudadanoapp.view.auth.theme.AuthDimens
import com.example.ciudadanoapp.view.auth.theme.AuthTypography

@Composable
fun AuthHeader(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AuthDimens.BannerHeight)
            .background(AuthColors.BannerGradient),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AuthColors.HeaderIconBackground)
                    .border(2.dp, AuthColors.HeaderIconBorder, CircleShape)
                    .padding(AuthDimens.HeaderShieldPadding),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(AuthDimens.HeaderShieldSize),
                    tint = AuthColors.White
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "SISTEMA POLICIAL",
                color = AuthColors.White,
                fontSize = AuthTypography.HeaderTitle,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                letterSpacing = 1.sp
            )
        }
    }
}
