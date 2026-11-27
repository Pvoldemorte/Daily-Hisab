
package com.dailyhisab.app

import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Entry(
    val id: Long,
    val title: String,
    val amount: Double,
    val kind: String,
    val account: String,
    val date: String
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                DailyHisabApp()
            }
        }
    }
}

fun Context.findFragmentActivity(): FragmentActivity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return current as? FragmentActivity
}

@Composable
fun DailyHisabApp() {
    val context = LocalContext.current
    val activity = context.findFragmentActivity()
    val prefs = remember {
        context.getSharedPreferences("daily_hisab", Context.MODE_PRIVATE)
    }

    var pinHash by remember {
        mutableStateOf(prefs.getString("pin_hash", null))
    }
    var unlocked by remember { mutableStateOf(pinHash == null) }
    var pin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }

    var entries by remember {
        mutableStateOf(
            loadEntries(prefs.getString("entries", "[]") ?: "[]")
        )
    }

    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("Expense") }
    var account by remember { mutableStateOf("Cash") }
    var filter by remember { mutableStateOf("All") }

    fun save(list: List<Entry>) {
        entries = list
        prefs.edit()
            .putString("entries", entriesToJson(list))
            .apply()
    }

    fun unlockWithBiometric() {
        if (activity == null) {
            pinError = "Unable to open fingerprint. Use your PIN."
            return
        }

        val manager = BiometricManager.from(activity)

        if (
            manager.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            ) != BiometricManager.BIOMETRIC_SUCCESS
        ) {
            pinError = "Fingerprint unavailable. Enter your PIN."
            return
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {

                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    super.onAuthenticationSucceeded(result)
                    unlocked = true
                    pinError = ""
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence
                ) {
                    super.onAuthenticationError(errorCode, errString)
                    pinError = "Use your 4-digit PIN to unlock."
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    pinError = "Fingerprint not recognized. Try again or use PIN."
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Daily Hisab")
            .setSubtitle("Use your fingerprint")
            .setNegativeButtonText("Use PIN instead")
            .build()

        prompt.authenticate(info)
    }

    if (!unlocked) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "Daily Hisab",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Text("Enter your 4-digit PIN")

            OutlinedTextField(
                value = pin,
                onValueChange = {
                    if (it.length <= 4 && it.all(Char::isDigit)) {
                        pin = it
                    }
                },
                label = { Text("PIN") }
            )

            Spacer(Modifier.height(12.dp))

            Button(onClick = {
                if (pin.length == 4 && sha256(pin) == pinHash) {
                    unlocked = true
                    pin = ""
                    pinError = ""
                } else {
                    pinError = "Incorrect PIN"
                }
            }) {
                Text("Unlock")
            }

            OutlinedButton(onClick = {
                unlockWithBiometric()
            }) {
                Text("Fingerprint unlock")
            }

            Text(
                pinError,
                color = MaterialTheme.colorScheme.error
            )
        }
        return
    }

    val cash = entries
        .filter { it.account == "Cash" }
        .sumOf {
            if (it.kind == "Income") it.amount else -it.amount
        }

    val bank = entries
        .filter { it.account == "Bank" }
        .sumOf {
            if (it.kind == "Income") it.amount else -it.amount
        }

    val shown = entries
        .filter { filter == "All" || it.kind == filter }
        .sortedByDescending { it.id }

    Scaffold(
        topBar = {
            TopAppBarCompat(
                title = "Daily Hisab",
                onLock = { unlocked = false }
            )
        }
    ) { padding ->

        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {

            Text(
                "Your balance",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Total balance")

                    Text(
                        "₹${money(cash + bank)}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Cash\n₹${money(cash)}")
                        Text("Bank\n₹${money(bank)}")
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                "Add transaction",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Description") }
            )

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Amount (₹)") }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = kind == "Income",
                    onClick = { kind = "Income" },
                    label = { Text("Income") }
                )

                FilterChip(
                    selected = kind == "Expense",
                    onClick = { kind = "Expense" },
                    label = { Text("Expense") }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = account == "Cash",
                    onClick = { account = "Cash" },
                    label = { Text("Cash") }
                )

                FilterChip(
                    selected = account == "Bank",
                    onClick = { account = "Bank" },
                    label = { Text("Bank") }
                )
            }

            Button(
                onClick = {
                    val value = amount.toDoubleOrNull()

                    if (title.isNotBlank() && value != null && value > 0) {
                        val date = SimpleDateFormat(
                            "dd MMM yyyy, hh:mm a",
                            Locale.getDefault()
                        ).format(Date())

                        save(
                            entries + Entry(
                                System.currentTimeMillis(),
                                title.trim(),
                                value,
                                kind,
                                account,
                                date
                            )
                        )

                        title = ""
                        amount = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save transaction")
            }

            Spacer(Modifier.height(18.dp))

            Text(
                "Transaction history",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("All", "Income", "Expense").forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f) }
                    )
                }
            }

            shown.forEach { item ->
                Card(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.title,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                "${item.date} • ${item.account}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Column {
                            Text(
                                "${if (item.kind == "Income") "+" else "-"}₹${money(item.amount)}"
                            )

                            TextButton(onClick = {
                                save(entries.filterNot { it.id == item.id })
                            }) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            if (pinHash == null) {
                var newPin by remember { mutableStateOf("") }

                Text(
                    "Set app PIN",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
                            newPin = it
                        }
                    },
                    label = { Text("Choose 4-digit PIN") }
                )

                Button(onClick = {
                    if (newPin.length == 4) {
                        val hashed = sha256(newPin)
                        prefs.edit()
                            .putString("pin_hash", hashed)
                            .apply()
                        pinHash = hashed
                    }
                }) {
                    Text("Save PIN")
                }
            }

            TextButton(onClick = {
                prefs.edit()
                    .remove("entries")
                    .remove("pin_hash")
                    .apply()

                entries = emptyList()
                pinHash = null
                unlocked = true
            }) {
                Text("Reset all app data")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAppBarCompat(title: String, onLock: () -> Unit) {
    TopAppBar(
        title = {
            Text(title, fontWeight = FontWeight.Bold)
        },
        actions = {
            TextButton(onClick = onLock) {
                Text("Lock")
            }
        }
    )
}

fun sha256(value: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray())
        .joinToString("") { "%02x".format(it) }

fun money(value: Double): String =
    String.format(Locale.US, "%,.2f", value)

fun entriesToJson(entries: List<Entry>): String {
    val array = JSONArray()

    entries.forEach {
        array.put(
            JSONObject()
                .put("id", it.id)
                .put("title", it.title)
                .put("amount", it.amount)
                .put("kind", it.kind)
                .put("account", it.account)
                .put("date", it.date)
        )
    }

    return array.toString()
}

fun loadEntries(raw: String): List<Entry> = try {
    val array = JSONArray(raw)

    (0 until array.length()).map { i ->
        val obj = array.getJSONObject(i)

        Entry(
            obj.getLong("id"),
            obj.getString("title"),
            obj.getDouble("amount"),
            obj.getString("kind"),
            obj.getString("account"),
            obj.getString("date")
        )
    }
} catch (_: Exception) {
    emptyList()
}
