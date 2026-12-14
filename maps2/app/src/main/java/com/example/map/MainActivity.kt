package com.example.map

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.example.map.map.view.MapScreen
import com.example.map.view.auth.LoginScreen
import com.example.map.viewmodel.AuthViewModel

class MainActivity : ComponentActivity() {

    private val authViewModel: AuthViewModel by viewModels {
        AuthViewModel.Factory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (authViewModel.hasStoredSession()) {
            openMap()
            return
        }

        setContent {
            LoginScreen(
                authViewModel = authViewModel,
                onLoginSuccess = { openMap() }
            )
        }
    }

    private fun openMap() {
        startActivity(Intent(this, MapScreen::class.java))
        finish()
    }
}