package br.com.idguard

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import android.os.Build
import android.provider.Settings

class PassportNfcChecker(
    private val activity: Activity,
    private val onResult: (PassportNfcResult) -> Unit,
    private val onError: (Throwable) -> Unit = {}
) {

    data class PassportNfcResult(
        val hasPassportTag: Boolean,
        val tagIdHex: String?,
        val techs: List<String>
    )

    private val nfcAdapter: NfcAdapter? = try {
        NfcAdapter.getDefaultAdapter(activity)
    } catch (t: Throwable) {
        onError(t); null
    }

    // singleTop pra cair em onNewIntent
    private val pendingIntent: PendingIntent by lazy {
        try {
            PendingIntent.getActivity(
                activity,
                0,
                Intent(activity, activity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
        } catch (t: Throwable) {
            onError(t)
            // fallback “inofensivo” pra não quebrar
            PendingIntent.getActivity(
                activity, 0, Intent(), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
        }
    }

    // techs comuns em passaporte (IsoDep é o alvo principal)
    private val techLists: Array<Array<String>> = arrayOf(
        arrayOf(IsoDep::class.java.name),
        arrayOf(NfcA::class.java.name),
        arrayOf(NfcB::class.java.name),
        arrayOf(NfcF::class.java.name),
        arrayOf(NfcV::class.java.name)
    )

    /**
     * Checa se o device tem NFC e se está ligado.
     * Se não estiver ligado, abre a tela de configurações de NFC.
     * Retorna true se dá pra usar NFC agora.
     */
    fun ensureNfcReady(openSettingsIfDisabled: Boolean = true): Boolean {
        val adapter = nfcAdapter ?: return false
        val enabled = try { adapter.isEnabled } catch (t: Throwable) { onError(t); false }
        if (!enabled && openSettingsIfDisabled) {
            try {
                activity.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
            } catch (t: Throwable) {
                onError(t)
            }
        }
        return enabled
    }

    fun onResume() {
        try {
            // tenta habilitar o dispatch só se tiver NFC e estiver ligado
            if (nfcAdapter != null && ensureNfcReady(openSettingsIfDisabled = false)) {
                nfcAdapter.enableForegroundDispatch(activity, pendingIntent, null, techLists)
            }
        } catch (t: Throwable) {
            onError(t)
        }

        // se o app abriu por NFC, processa já
        handleIntent(activity.intent)
    }

    fun onPause() {
        try {
            nfcAdapter?.disableForegroundDispatch(activity)
        } catch (t: Throwable) {
            onError(t)
        }
    }

    fun handleIntent(intent: Intent?) {
        try {
            if (intent == null) return
            val action = intent.action ?: return
            if (
                action == NfcAdapter.ACTION_TAG_DISCOVERED ||
                action == NfcAdapter.ACTION_TECH_DISCOVERED ||
                action == NfcAdapter.ACTION_NDEF_DISCOVERED
            ) {
                val tag: Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
                }

                if (tag != null) {
                    val idHex = tag.id?.joinToString("") { b -> "%02X".format(b) }
                    val techs = tag.techList?.toList().orEmpty()
                    onResult(PassportNfcResult(true, idHex, techs))
                } else {
                    onResult(PassportNfcResult(false, null, emptyList()))
                }
            }
        } catch (t: Throwable) {
            onError(t)
            // fallback de segurança
            onResult(PassportNfcResult(false, null, emptyList()))
        }
    }
}
