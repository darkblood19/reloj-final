package com.example.myapplication.data.repository

import com.example.myapplication.data.manager.SettingsManager
import com.example.myapplication.data.model.SensorData
import com.example.myapplication.data.remote.SensorApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MongoRepository @Inject constructor(
    private val sensorApi: SensorApi,
    private val settingsManager: SettingsManager
) {
    private val _connectionStatus = MutableStateFlow(ConnectionStatus.CONNECTING)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    enum class ConnectionStatus {
        CONNECTED, DISCONNECTED, CONNECTING, ERROR
    }

    suspend fun checkConnection() {
        try {
            _connectionStatus.value = ConnectionStatus.CONNECTING
            val baseUrl = settingsManager.mongoUriFlow.first() ?: return
            
            Timber.i("DEBUG_SYNC_CLOUD: Verificando salud en $baseUrl")
            val response = sensorApi.checkHealth(baseUrl)
            
            if (response.isSuccessful || response.code() == 404) {
                // Si responde 200 o incluso 404 (pero responde), el servidor está vivo
                _connectionStatus.value = ConnectionStatus.CONNECTED
                _errorMessage.value = null
                Timber.i("DEBUG_SYNC_CLOUD: Servidor Render detectado y activo.")
            } else {
                _connectionStatus.value = ConnectionStatus.ERROR
                _errorMessage.value = "Servidor respondió con código ${response.code()}"
            }
        } catch (e: Exception) {
            _connectionStatus.value = ConnectionStatus.ERROR
            _errorMessage.value = "Sin respuesta de Render (¿está durmiendo?)"
            Timber.e("DEBUG_SYNC_CLOUD: Error de conexión: ${e.message}")
        }
    }

    suspend fun syncData(data: SensorData?): Boolean {
        if (data == null) return false
        
        try {
            val baseUrl = settingsManager.mongoUriFlow.first() ?: throw Exception("URL no configurada")
            // Revertimos a /api/sensors/batch que es la que el servidor reconoce (aunque diera 500)
            val fullUrl = if (baseUrl.endsWith("/")) "${baseUrl}api/sensors/batch" else "$baseUrl/api/sensors/batch"
            
            Timber.i("DEBUG_SYNC_CLOUD: Iniciando subida a $fullUrl")
            val response = sensorApi.sendSensorDataBatch(fullUrl, listOf(data))
            
            if (response.isSuccessful) {
                Timber.i("DEBUG_SYNC_CLOUD: ¡ÉXITO! Datos guardados correctamente.")
                _connectionStatus.value = ConnectionStatus.CONNECTED
                _errorMessage.value = null
                return true
            } else {
                Timber.e("DEBUG_SYNC_CLOUD: Error del servidor: ${response.code()}")
                if (response.code() == 404) {
                    val altUrl = if (baseUrl.endsWith("/")) "${baseUrl}api/sensors" else "$baseUrl/api/sensors"
                    Timber.d("DEBUG_SYNC_CLOUD: Probando ruta alternativa: $altUrl")
                    val altResponse = sensorApi.sendSensorData(altUrl, data)
                    if (altResponse.isSuccessful) {
                        Timber.i("DEBUG_SYNC_CLOUD: ¡ÉXITO en ruta alternativa!")
                        _connectionStatus.value = ConnectionStatus.CONNECTED
                        _errorMessage.value = null
                        return true
                    }
                }
            }

            // Si llegamos aquí, falló con 500 o similar
            _connectionStatus.value = ConnectionStatus.ERROR
            _errorMessage.value = "Error ${response.code()}: El servidor tiene un problema interno"
            return false

        } catch (e: Exception) {
            _connectionStatus.value = ConnectionStatus.ERROR
            _errorMessage.value = "Error de red: ${e.message}"
            return false
        }
    }

    suspend fun manualSync(data: SensorData?) {
        _connectionStatus.value = ConnectionStatus.CONNECTING
        val success = syncData(data)
        if (!success && _errorMessage.value == null) {
            _errorMessage.value = "Error desconocido al sincronizar"
        }
    }
}
