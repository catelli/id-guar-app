package br.com.idguard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import br.com.idguard.api.DocumentValidationRequest
import br.com.idguard.api.RetrofitClient
import br.com.idguard.data.ValidationResultManager
import br.com.idguard.ui.theme.IdGuardTheme
import br.com.idguard.utils.ImageUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class DocumentCameraActivity : ComponentActivity() {
    private lateinit var cameraExecutor: ExecutorService
    private var validationId: String? = null
    
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // Permission granted, camera will be started in the composable
        } else {
            Toast.makeText(this, "Permissão da câmera é necessária", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()
        validationId = ValidationResultManager.startNewValidation()
        
        // Check camera permission
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
        
        setContent {
            IdGuardTheme {
                DocumentCameraScreen(
                    onValidationSuccess = {
                        // Navigate to success screen
                        startActivity(Intent(this, DocumentValidationActivity::class.java))
                        finish()
                    },
                    onError = { exception ->
                        Toast.makeText(this, "Erro: ${exception}", Toast.LENGTH_SHORT).show()
                        Log.e("DocumentCamera", "Validation failed", exception)
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
}

enum class DocumentSide {
    FRONT, BACK
}

@Composable
fun DocumentCameraScreen(
    onValidationSuccess: () -> Unit,
    onError: (Exception) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    
    var imageCapture: ImageCapture? by remember { mutableStateOf(null) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    
    // State for document side and validation
    var currentSide by remember { mutableStateOf(DocumentSide.FRONT) }
    var isValidating by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(3) }
    var isCountdownActive by remember { mutableStateOf(false) }
    var lastError by remember { mutableStateOf<String?>(null) }
    
    // Clear error message after a few seconds
    LaunchedEffect(lastError) {
        if (lastError != null) {
            delay(3000)
            lastError = null
        }
    }
    
    // Auto capture timer effect
    LaunchedEffect(isCountdownActive) {
        if (isCountdownActive) {
            while (countdown > 0) {
                delay(1000)
                countdown--
            }
            if (countdown == 0) {
                // Capture image automatically
                captureAndValidateImage(
                    imageCapture = imageCapture,
                    context = context,
                    cameraExecutor = cameraExecutor,
                    currentSide = currentSide,
                    onValidationResult = { isValid ->
                        isValidating = false
                        if (isValid) {
                            if (currentSide == DocumentSide.FRONT) {
                                currentSide = DocumentSide.BACK
                                countdown = 3
                                isCountdownActive = true
                            } else {
                                // Both sides validated, save result and go to success
                                ValidationResultManager.saveCurrentResult(context)
                                onValidationSuccess()
                            }
                        } else {
                            // Documento não é válido, tenta novamente
                            countdown = 3
                            isCountdownActive = true
                        }
                    },
                    onError = { exception ->
                        isValidating = false
                        // Requisição falhou, tenta novamente sem prosseguir
                        lastError = "Erro de conexão, tentando novamente..."
                        countdown = 3
                        isCountdownActive = true
                        // Log do erro para debug
                        Log.e("DocumentCamera", "Erro na requisição, tentando novamente: ${exception.message}")
                    }
                )
                isValidating = true
                isCountdownActive = false
            }
        }
    }
    
    // Start countdown when component loads
    LaunchedEffect(Unit) {
        delay(1000) // Wait 1 second before starting
        isCountdownActive = true
    }
    
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    
                    imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                        .build()
                    
                    val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                    
                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview,
                            imageCapture
                        )
                    } catch (exc: Exception) {
                        Log.e("DocumentCamera", "Use case binding failed", exc)
                    }
                    
                }, ContextCompat.getMainExecutor(ctx))
                
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )
        
        // Document Guide Overlay
        DocumentGuideOverlay(
            modifier = Modifier.fillMaxSize()
        )
        
        // Side Indicators
        DocumentSideIndicators(
            currentSide = currentSide,
            modifier = Modifier.fillMaxSize()
        )
        
        // Status and Countdown Overlay
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 100.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isValidating) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color.Blue.copy(alpha = 0.8f)
                    ),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Validando documento...",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else if (lastError != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color.Red.copy(alpha = 0.8f)
                    ),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = lastError!!,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else if (isCountdownActive && countdown > 0) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFFF9800).copy(alpha = 0.8f)
                    ),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Capturando em $countdown...",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }
    
    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
        }
    }
}

@Composable
fun DocumentGuideOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val canvasWidth = size.width
        val canvasHeight = size.height
        
        // Calculate rectangle dimensions (roughly A4 ratio)
        val rectWidth = canvasWidth * 0.8f
        val rectHeight = rectWidth * 0.7f // A4-like ratio
        
        val rectLeft = (canvasWidth - rectWidth) / 2
        val rectTop = (canvasHeight - rectHeight) / 2
        
        // Semi-transparent overlay
        drawRect(
            color = Color.Black.copy(alpha = 0.5f),
            size = Size(canvasWidth, canvasHeight)
        )
        
        // Clear rectangle area
        drawRect(
            color = Color.Transparent,
            topLeft = Offset(rectLeft, rectTop),
            size = Size(rectWidth, rectHeight),
            blendMode = androidx.compose.ui.graphics.BlendMode.Clear
        )
        
        // Draw dashed border for document guide
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(rectLeft, rectTop),
            size = Size(rectWidth, rectHeight),
            cornerRadius = CornerRadius(16f, 16f),
            style = Stroke(
                width = 4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 10f), 0f)
            )
        )
        
        // Draw corner indicators
        val cornerSize = 40f
        val cornerStroke = 6f
        
        // Top-left corner
        drawLine(
            color = Color.White,
            start = Offset(rectLeft, rectTop + cornerSize),
            end = Offset(rectLeft, rectTop),
            strokeWidth = cornerStroke
        )
        drawLine(
            color = Color.White,
            start = Offset(rectLeft, rectTop),
            end = Offset(rectLeft + cornerSize, rectTop),
            strokeWidth = cornerStroke
        )
        
        // Top-right corner
        drawLine(
            color = Color.White,
            start = Offset(rectLeft + rectWidth - cornerSize, rectTop),
            end = Offset(rectLeft + rectWidth, rectTop),
            strokeWidth = cornerStroke
        )
        drawLine(
            color = Color.White,
            start = Offset(rectLeft + rectWidth, rectTop),
            end = Offset(rectLeft + rectWidth, rectTop + cornerSize),
            strokeWidth = cornerStroke
        )
        
        // Bottom-left corner
        drawLine(
            color = Color.White,
            start = Offset(rectLeft, rectTop + rectHeight - cornerSize),
            end = Offset(rectLeft, rectTop + rectHeight),
            strokeWidth = cornerStroke
        )
        drawLine(
            color = Color.White,
            start = Offset(rectLeft, rectTop + rectHeight),
            end = Offset(rectLeft + cornerSize, rectTop + rectHeight),
            strokeWidth = cornerStroke
        )
        
        // Bottom-right corner
        drawLine(
            color = Color.White,
            start = Offset(rectLeft + rectWidth - cornerSize, rectTop + rectHeight),
            end = Offset(rectLeft + rectWidth, rectTop + rectHeight),
            strokeWidth = cornerStroke
        )
        drawLine(
            color = Color.White,
            start = Offset(rectLeft + rectWidth, rectTop + rectHeight - cornerSize),
            end = Offset(rectLeft + rectWidth, rectTop + rectHeight),
            strokeWidth = cornerStroke
        )
    }
}

@Composable
fun DocumentSideIndicators(
    currentSide: DocumentSide,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {

        // ANIMAÇÃO DE SCAN: fica por baixo
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio( 1.6f) // mesmo ratio que vc usa
                .clip(RoundedCornerShape(16.dp))
        ) {
            ScanningLineWithTrail(
                modifier = Modifier.fillMaxSize(), // ocupa toda a área do box acima
                speedMs = 2000,
                lineThickness =  3f,
                trailCount =  12,
                trailGap =  5f
            )
        }

        // INDICADORES: ficam por cima
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-120).dp)
                .fillMaxWidth()
                .zIndex(1f), // garante que fique acima, se quiser
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (currentSide == DocumentSide.BACK)
                        Color.Green.copy(alpha = 0.8f)
                    else
                        Color.Black.copy(alpha = 0.7f)
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "FRENTE",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (currentSide == DocumentSide.FRONT) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.width(24.dp))

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (currentSide == DocumentSide.FRONT)
                        Color.Green.copy(alpha = 0.8f)
                    else
                        Color.Black.copy(alpha = 0.7f)
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "VERSO",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (currentSide == DocumentSide.BACK) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }

}

private fun captureAndValidateImage(
    imageCapture: ImageCapture?,
    context: android.content.Context,
    cameraExecutor: ExecutorService,
    currentSide: DocumentSide,
    onValidationResult: (Boolean) -> Unit,
    onError: (Exception) -> Unit
) {
    val imageCapture = imageCapture ?: return
    
    val photoFile = File(
        context.getExternalFilesDir(null),
        SimpleDateFormat("yyyy-MM-dd-HH-mm-ss-SSS", Locale.US).format(System.currentTimeMillis()) + ".jpg"
    )
    
    val outputFileOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
    
    imageCapture.takePicture(
        outputFileOptions,
        cameraExecutor,
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                Log.d("DocumentCapture", "Imagem capturada com sucesso: ${photoFile.absolutePath}")
                Log.d("DocumentCapture", "Tamanho do arquivo: ${photoFile.length()} bytes")
                Log.d("DocumentCapture", "Lado atual: $currentSide")
                
                // Convert image to base64 and validate
                val base64Image = ImageUtils.fileToBase64(photoFile)
                if (base64Image != null) {
                    Log.d("DocumentCapture", "Conversão para base64 bem-sucedida")
                    validateDocument(context, base64Image, photoFile.absolutePath, currentSide, onValidationResult, onError)
                } else {
                    Log.e("DocumentCapture", "Falha na conversão para base64")
                    onError(Exception("Erro ao converter imagem para base64"))
                }
            }
            
            override fun onError(exception: ImageCaptureException) {
                Log.e("DocumentCapture", "Erro ao capturar imagem: ${exception.message}", exception)
                onError(exception)
            }
        }
    )
}

private fun validateDocument(
    context: android.content.Context,
    base64Image: String,
    imagePath: String,
    currentSide: DocumentSide,
    onValidationResult: (Boolean) -> Unit,
    onError: (Exception) -> Unit
) {
    val activity = context as ComponentActivity
    activity.lifecycleScope.launch {
        try {
            val request = DocumentValidationRequest(
                image = base64Image
            )
            
            Log.d("DocumentValidation", "Enviando requisição para API...")
            Log.d("DocumentValidation", "URL: ${RetrofitClient.documentValidationApi}")
            Log.d("DocumentValidation", "Tamanho da imagem base64: ${base64Image.length} caracteres")
            
            val response = RetrofitClient.documentValidationApi.validateDocument(request)
            
            Log.d("DocumentValidation", "Resposta recebida - Status Code: ${response.code()}")
            Log.d("DocumentValidation", "Response Headers: ${response.headers()}")
            
            if (response.isSuccessful) {
                val validationResponse = response.body()
                Log.d("DocumentValidation", "Response Body: $validationResponse")
                
                if (validationResponse != null) {
                    Log.d("DocumentValidation", "Success: ${validationResponse.success}")
                    Log.d("DocumentValidation", "Message: ${validationResponse.message}")
                    Log.d("DocumentValidation", "Is Valid: ${validationResponse.documentValidation.isValid}")
                    Log.d("DocumentValidation", "Confidence: ${validationResponse.documentValidation.confidence}")
                    Log.d("DocumentValidation", "Document Type: ${validationResponse.documentValidation.documentTypeDetected}")
                    Log.d("DocumentValidation", "Processing Time: ${validationResponse.processingTime}s")
                    
                    val apiIsValid = validationResponse.documentValidation.isValid
                    val documentType = validationResponse.documentValidation.documentTypeDetected
                    
                    // Se document_type_detected não for null, considera válido
                    val finalIsValid = if (documentType != null && documentType.isNotEmpty()) {
                        Log.d("DocumentValidation", "Document type detectado: '$documentType' - Considerando válido")
                        true
                    } else {
                        Log.d("DocumentValidation", "Document type é null/vazio - Usando is_valid da API: $apiIsValid")
                        apiIsValid
                    }
                    
                    Log.d("DocumentValidation", "Resultado final: isValid = $finalIsValid (API: $apiIsValid, DocumentType: '$documentType')")
                    
                    // Save result to manager
                    if (currentSide == DocumentSide.FRONT) {
                        ValidationResultManager.updateFrontResult(imagePath, validationResponse)
                    } else {
                        ValidationResultManager.updateBackResult(imagePath, validationResponse)
                    }
                    
                    onValidationResult(finalIsValid)
                } else {
                    Log.e("DocumentValidation", "Response body é null")
                    onError(Exception("Response body é null"))
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e("DocumentValidation", "Erro HTTP ${response.code()}: $errorBody")
                onError(Exception("Erro na API: ${response.code()} - $errorBody"))
            }
        } catch (e: Exception) {
            Log.e("DocumentValidation", "Exceção durante validação: ${e.message}", e)
            onError(e)
        }
    }
}
