package br.com.idguard.api

import com.google.gson.annotations.SerializedName

data class DocumentValidationRequest(
    @SerializedName("image")
    val image: String,
    
    @SerializedName("document_type")
    val documentType: String = "auto",
    
    @SerializedName("confidence_threshold")
    val confidenceThreshold: Double = 0.7,
    
    @SerializedName("extract_data")
    val extractData: Boolean = true,
    
    @SerializedName("validate_format")
    val validateFormat: Boolean = true
)

data class DocumentValidationResponse(
    @SerializedName("success")
    val success: Boolean,
    
    @SerializedName("message")
    val message: String,
    
    @SerializedName("document_validation")
    val documentValidation: DocumentValidation,
    
    @SerializedName("ocr_result")
    val ocrResult: OcrResult,
    
    @SerializedName("processing_time")
    val processingTime: Double
)

data class DocumentValidation(
    @SerializedName("is_valid")
    val isValid: Boolean,
    
    @SerializedName("confidence")
    val confidence: Double,
    
    @SerializedName("document_type_detected")
    val documentTypeDetected: String,
    
    @SerializedName("validation_checks")
    val validationChecks: ValidationChecks,
    
    @SerializedName("issues_found")
    val issuesFound: List<String>
)

data class ValidationChecks(
    @SerializedName("resolution_ok")
    val resolutionOk: Boolean,
    
    @SerializedName("brightness_ok")
    val brightnessOk: Boolean,
    
    @SerializedName("has_cnh_number")
    val hasCnhNumber: Boolean,
    
    @SerializedName("valid_category")
    val validCategory: Boolean,
    
    @SerializedName("valid_cpf")
    val validCpf: Boolean
)

data class OcrResult(
    @SerializedName("success")
    val success: Boolean,
    
    @SerializedName("confidence")
    val confidence: Double,
    
    @SerializedName("ocr_service")
    val ocrService: String,
    
    @SerializedName("raw_text")
    val rawText: String,
    
    @SerializedName("extracted_data")
    val extractedData: ExtractedData,
    
    @SerializedName("modifiedBase64")
    val modifiedBase64: String,
    
    @SerializedName("processing_time")
    val processingTime: Double
)

data class ExtractedData(
    @SerializedName("name")
    val name: String?,
    
    @SerializedName("cnhNumber")
    val cnhNumber: String?,
    
    @SerializedName("cpfNumber")
    val cpfNumber: String?,
    
    @SerializedName("category")
    val category: String?,
    
    @SerializedName("expirationDate")
    val expirationDate: String?,
    
    @SerializedName("birthDate")
    val birthDate: String?,
    
    @SerializedName("issueDate")
    val issueDate: String?
)
