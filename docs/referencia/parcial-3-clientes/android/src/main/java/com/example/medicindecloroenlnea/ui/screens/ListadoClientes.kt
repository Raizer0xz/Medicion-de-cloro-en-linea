package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.medicindecloroenlnea.data.remote.CloroApiClient
import com.example.medicindecloroenlnea.domain.model.ClienteUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

@Composable
fun ListadoClientesScreen() {
    val context = LocalContext.current
    val api = remember(context) { CloroApiClient(context).service }
    var clientes by remember { mutableStateOf(emptyList<ClienteUiState>()) }
    var cargando by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var intento by remember { mutableIntStateOf(0) }

    LaunchedEffect(api, intento) {
        cargando = true
        error = null
        try {
            clientes = withContext(Dispatchers.IO) { api.clientes() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (networkError: IOException) {
            error = "No se pudo conectar con el backend. Revisa la conexión e inténtalo otra vez."
        } catch (httpError: HttpException) {
            error = "El backend respondió con error HTTP ${httpError.code()}."
        } finally {
            cargando = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Clientes", style = MaterialTheme.typography.headlineSmall)
        when {
            cargando -> CircularProgressIndicator()
            error != null -> {
                Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                Button(onClick = { intento++ }) {
                    Text("Reintentar")
                }
            }
            clientes.isEmpty() -> Text("No hay clientes registrados.")
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(clientes, key = ClienteUiState::rut) { cliente ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(cliente.nombre, style = MaterialTheme.typography.titleMedium)
                            Text("RUT: ${cliente.rut}")
                            Text("Dirección: ${cliente.direccion}")
                        }
                    }
                }
            }
        }
    }
}
