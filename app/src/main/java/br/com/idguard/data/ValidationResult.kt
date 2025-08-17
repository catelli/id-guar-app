package br.com.idguard.data

import br.com.idguard.api.DocumentValidationResponse
import java.util.Date

data class ValidationResult(
    val id: String,
    val timestamp: Date,
    val frontImagePath: String?,
    val backImagePath: String?,
    val frontResponse: DocumentValidationResponse?,
    val backResponse: DocumentValidationResponse?,
    val isComplete: Boolean
) {
    fun getDisplayName(): String {
        val documentType = frontResponse?.documentValidation?.documentTypeDetected ?: "Documento"
        val dateStr = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault()).format(timestamp)
        return "$documentType - $dateStr"
    }
    
    fun isValid(): Boolean {
        return frontResponse?.documentValidation?.isValid == true && 
               backResponse?.documentValidation?.isValid == true
    }
}
