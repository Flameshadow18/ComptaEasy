package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.ComptaDatabase
import com.example.data.local.ComptaRepository
import com.example.ui.ComptaEasyApp
import com.example.ui.theme.ComptaEasyTheme
import com.example.ui.viewmodel.ComptaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = ComptaDatabase.getInstance(applicationContext)
        val repository = ComptaRepository(database.comptaDao())

        setContent {
            ComptaEasyTheme {
                val vm: ComptaViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { ComptaViewModel(repository) }
                    },
                )
                ComptaEasyApp(viewModel = vm)
            }
        }
    }
}
