package com.signalbridge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.signalbridge.ui.theme.SignalBridgeTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.signalbridge.core.di.AppContainer
import com.signalbridge.p2p.P2pDebugScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SignalBridgeTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    P2pDebugScreen(Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Composable
fun TestScreen(modifier: Modifier = Modifier) {
    val card by AppContainer.medicalCardRepository.getCard().collectAsState(initial = null)
    val score by AppContainer.kitRepository.readinessScore().collectAsState(initial = 0)
    val messages = remember { mutableStateListOf<String>() }

    LaunchedEffect(Unit) {
        AppContainer.peerMessenger.start()
        AppContainer.peerMessenger.incoming.collect { messages.add(0, "${it.senderName}: ${it.status}") }
    }

    Column(modifier.padding(24.dp)) {
        Text("Kart: ${card?.toSummary()}")
        Text("Hazırlık puanı: $score")
        Text("Gelen mesajlar:")
        messages.forEach { Text(it) }
    }
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    SignalBridgeTheme {
        Greeting("Android")
    }
}