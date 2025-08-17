package br.com.idguard.data

import android.content.Context
import android.content.SharedPreferences
import br.com.idguard.api.DocumentValidationResponse
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.*

object ValidationResultManager {
    private const val PREFS_NAME = "validation_results"
    private const val KEY_RESULTS = "results"
    private val gson = Gson()
    
    private var currentResult: ValidationResult? = null
    
    fun startNewValidation(): String {
        val id = UUID.randomUUID().toString()
        currentResult = ValidationResult(
            id = id,
            timestamp = Date(),
            frontImagePath = null,
            backImagePath = null,
            frontResponse = null,
            backResponse = null,
            isComplete = false
        )
        return id
    }
    
    fun updateFrontResult(imagePath: String, response: DocumentValidationResponse) {
        currentResult?.let { result ->
            currentResult = result.copy(
                frontImagePath = imagePath,
                frontResponse = response
            )
        }
    }
    
    fun updateBackResult(imagePath: String, response: DocumentValidationResponse) {
        currentResult?.let { result ->
            currentResult = result.copy(
                backImagePath = imagePath,
                backResponse = response,
                isComplete = true
            )
        }
    }
    
    fun saveCurrentResult(context: Context) {
        currentResult?.let { result ->
            if (result.isComplete) {
                val results = getAllResults(context).toMutableList()
                results.add(0, result) // Add to beginning of list
                saveResults(context, results)
                currentResult = null
            }
        }
    }
    
    fun getAllResults(context: Context): List<ValidationResult> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_RESULTS, null) ?: return emptyList()
        
        return try {
            val type = object : TypeToken<List<ValidationResult>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    private fun saveResults(context: Context, results: List<ValidationResult>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = gson.toJson(results)
        prefs.edit().putString(KEY_RESULTS, json).apply()
    }
    
    fun getResultById(context: Context, id: String): ValidationResult? {
        return getAllResults(context).find { it.id == id }
    }
    
    fun clearAllResults(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }
}
