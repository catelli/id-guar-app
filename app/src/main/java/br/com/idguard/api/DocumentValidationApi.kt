package br.com.idguard.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface DocumentValidationApi {
    @POST("validate-document")
    suspend fun validateDocument(@Body request: DocumentValidationRequest): Response<DocumentValidationResponse>
}
