package br.com.idguard

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.com.idguard.ui.theme.IdGuardTheme

class MainActivity : ComponentActivity() {

    private var routedFromNfc = false

    companion object {
        const val EXTRA_PASSPORT_TAG_ID = "passport_nfc_tag_id"
        const val EXTRA_PASSPORT_TECHS = "passport_nfc_techs"
    }

    private lateinit var nfcChecker: PassportNfcChecker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()



       // onCreate
        nfcChecker = PassportNfcChecker(
            activity = this,
            onResult = { result ->
                if (result.hasPassportTag && !routedFromNfc) {
                    routedFromNfc = true
                    startActivity(
                        Intent(this, ResultsListActivity::class.java).apply {
                            putExtra(EXTRA_PASSPORT_TAG_ID, result.tagIdHex)
                            putExtra(EXTRA_PASSPORT_TECHS, result.techs.toTypedArray())
                        }
                    )
                }
            },
            onError = { t ->
                // trata do jeito que preferir; exemplo simples:
                android.util.Log.e("PassportNfcChecker", "NFC error", t)
                android.widget.Toast
                    .makeText(this, "Falha ao ler NFC: ${t.message ?: "erro desconhecido"}", android.widget.Toast.LENGTH_SHORT)
                    .show()
            }
        )

        setContent {
            IdGuardTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    MainScreen(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        nfcChecker.onResume()
    }

    override fun onPause() {
        nfcChecker.onPause()
        super.onPause()
    }

}

@Composable
fun MainScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "ID Guard",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(bottom = 32.dp)
        )
        Text(
            text = "Capture e proteja seus documentos",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(bottom = 48.dp)
        )
        Button(
            onClick = {
                val intent = Intent(context, DocumentCameraActivity::class.java)
                context.startActivity(intent)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .height(56.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text("Capturar Documento")
        }
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(
            onClick = {
                val intent = Intent(context, ResultsListActivity::class.java)
                context.startActivity(intent)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .height(56.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AccountBox,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text("Ver Resultados")
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MainScreenPreview() {
    IdGuardTheme { MainScreen() }
}
