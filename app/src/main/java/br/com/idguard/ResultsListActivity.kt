package br.com.idguard

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.idguard.data.ValidationResult
import br.com.idguard.data.ValidationResultManager
import br.com.idguard.ui.theme.IdGuardTheme

class ResultsListActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Lê os extras vindos da MainActivity
        val passportTagId = intent.getStringExtra(MainActivity.EXTRA_PASSPORT_TAG_ID)
        val passportTechs = intent.getStringArrayExtra(MainActivity.EXTRA_PASSPORT_TECHS)?.toList().orEmpty()

        setContent {
            IdGuardTheme {
                ResultsListScreen(
                    onBackClick = { finish() },
                    onResultClick = { result ->
                        val i = Intent(this, ResultDetailActivity::class.java).apply {
                            putExtra("result_id", result.id)
                        }
                        startActivity(i)
                    },
                    passportTagId = passportTagId,
                    passportTechs = passportTechs
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsListScreen(
    onBackClick: () -> Unit,
    onResultClick: (ValidationResult) -> Unit,
    passportTagId: String?,
    passportTechs: List<String>
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var results by remember { mutableStateOf<List<ValidationResult>>(emptyList()) }

    LaunchedEffect(Unit) {
        results = ValidationResultManager.getAllResults(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "Histórico de Validações",
                    fontWeight = FontWeight.Bold
                )
            },
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Voltar"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.primary,
                titleContentColor = Color.White,
                navigationIconContentColor = Color.White
            )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card NFC (aparece no topo se houver tag)
            if (!passportTagId.isNullOrBlank()) {
                item {
                    NfcResultCard(
                        tagId = passportTagId,
                        techs = passportTechs
                    )
                }
            }

            if (results.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Nenhuma validação encontrada",
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Capture um documento para ver os resultados aqui",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(results) { result ->
                    ResultItem(
                        result = result,
                        onClick = { onResultClick(result) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NfcResultCard(
    tagId: String,
    techs: List<String>
) {
    val clipboard = LocalClipboardManager.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = Icons.Default.Info, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Passaporte NFC detectado",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(tagId))
                }) {
                    Text("Copiar ID")
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Tag ID (HEX)",
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                text = tagId,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (techs.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Tecnologias",
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(6.dp))
                TechChips(techs = techs)
            }
        }
    }
}

@Composable
private fun TechChips(techs: List<String>) {
    // simples e leve: 3 por linha
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        techs.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { tech ->
                    AssistChip(
                        onClick = { /* no-op */ },
                        label = { Text(tech.substringAfterLast('.')) }
                    )
                }
            }
        }
    }
}

@Composable
fun ResultItem(
    result: ValidationResult,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (result.isValid()) Icons.Default.CheckCircle else Icons.Default.CheckCircle,
                contentDescription = if (result.isValid()) "Válido" else "Válido",
                tint = if (result.isValid()) Color(0xFF4CAF50) else Color(0xFF4CAF50),
                modifier = Modifier.size(32.dp)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = result.getDisplayName(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (result.isValid()) "Documento válido" else "Documento inválido",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (result.frontResponse?.documentValidation?.confidence != null) {
                    Text(
                        text = "Confiança: ${(result.frontResponse.documentValidation.confidence * 100).toInt()}%",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
