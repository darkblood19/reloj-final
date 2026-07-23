package com.example.myapplication.data

import com.example.myapplication.BuildConfig
import com.mongodb.kotlin.client.coroutine.MongoClient
import org.bson.Document
import timber.log.Timber

class MongoDBManager {
    private val connectionString = BuildConfig.MONGODB_URI
    private val client = MongoClient.create(connectionString)
    private val database = client.getDatabase("Escuela")
    private val collection = database.getCollection<Document>("LecturasSensores")

    suspend fun saveReading(reading: SensorReading) {
        try {
            val doc = Document()
                .append("sensorName", reading.sensorName)
                .append("value", reading.value.toDouble()) // Mongo prefiere Double
                .append("timestamp", reading.timestamp)
            
            collection.insertOne(doc)
            Timber.d("Dato enviado a MongoDB Atlas")
        } catch (e: Exception) {
            Timber.e(e, "Error al insertar en MongoDB Atlas.")
        }
    }
    
    companion object {
        @Volatile
        private var INSTANCE: MongoDBManager? = null

        fun getInstance(): MongoDBManager {
            return INSTANCE ?: synchronized(this) {
                val instance = MongoDBManager()
                INSTANCE = instance
                instance
            }
        }
    }
}
