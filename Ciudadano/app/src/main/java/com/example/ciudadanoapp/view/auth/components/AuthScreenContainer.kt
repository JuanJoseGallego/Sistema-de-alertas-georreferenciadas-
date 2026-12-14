package com.example.ciudadanoapp.view.auth.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.example.ciudadanoapp.view.auth.theme.AuthColors
import com.example.ciudadanoapp.view.auth.theme.AuthDimens

@Composable
fun AuthScreenContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AuthColors.ScreenBackgroundGradient),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .padding(
                    horizontal = 16.dp,
                    vertical = 30.dp
                )
                .widthIn(max = AuthDimens.CardWidth)
                .fillMaxWidth()
                .heightIn(min = AuthDimens.CardMinHeight)
                .shadow(16.dp, RoundedCornerShape(AuthDimens.CardCornerRadius))
                .clip(RoundedCornerShape(AuthDimens.CardCornerRadius)),
            color = AuthColors.White,
            shape = RoundedCornerShape(AuthDimens.CardCornerRadius)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AuthHeader()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = AuthDimens.FormHorizontalPadding,
                            end = AuthDimens.FormHorizontalPadding,
                            top = AuthDimens.FormTopPadding,
                            bottom = AuthDimens.FormBottomPadding
                        )
                ) {
                    content()
                }
            }
        }
    }
}
