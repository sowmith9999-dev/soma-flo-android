package dev.somaflo.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import dev.somaflo.app.assistant.LocalAssistant
import dev.somaflo.app.organizer.OrganizerStore
import dev.somaflo.app.reminders.ReminderReceiver
import dev.somaflo.app.research.CloudProvider
import dev.somaflo.app.research.ResearchClient
import dev.somaflo.app.security.SecureKeyStore
import dev.somaflo.app.ui.SomaFloApp
import java.io.File
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val assistant = LocalAssistant()
    private lateinit var keyStore: SecureKeyStore
    private lateinit var organizer: OrganizerStore
    private val preferences by lazy { getSharedPreferences("somaflo", MODE_PRIVATE) }
    private val modelStatus = mutableStateOf("No offline model loaded")

    private val modelPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importModel(uri)
    }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keyStore = SecureKeyStore(this)
        organizer = OrganizerStore(this)
        createNotificationChannel()

        setContent {
            val providerState = remember {
                mutableStateOf(
                    runCatching { CloudProvider.valueOf(preferences.getString(PROVIDER_PREF, null) ?: "") }
                        .getOrNull() ?: CloudProvider.OPENAI
                )
            }

            LaunchedEffect(Unit) {
                val savedPath = preferences.getString(MODEL_PATH_PREF, null)
                if (savedPath != null && File(savedPath).isFile) {
                    modelStatus.value = "Loading local model…"
                    worker.execute {
                        try {
                            assistant.loadModel(savedPath)
                            runOnUiThread { modelStatus.value = "Offline model ready" }
                        } catch (error: Exception) {
                            runOnUiThread {
                                modelStatus.value = "Could not load model: ${error.message ?: "unknown error"}"
                            }
                        }
                    }
                }
            }

            SomaFloApp(
                modelStatus = modelStatus.value,
                selectedProvider = providerState.value,
                keyIsSaved = keyStore::hasKey,
                items = { kind -> organizer.items(kind) },
                onImportModel = { modelPicker.launch(arrayOf("*/*")) },
                onSend = { prompt, onlineResearch, onResult ->
                    val provider = providerState.value
                    worker.execute {
                        val result = try {
                            if (onlineResearch) {
                                ResearchClient(keyStore).answer(prompt, provider)
                            } else {
                                assistant.reply(prompt)
                            }
                        } catch (error: Exception) {
                            "I couldn't complete that request: ${error.message ?: error.javaClass.simpleName}"
                        }
                        runOnUiThread { onResult(result) }
                    }
                },
                onSelectProvider = { provider ->
                    providerState.value = provider
                    preferences.edit().putString(PROVIDER_PREF, provider.name).apply()
                },
                onSaveKey = { provider, secret -> keyStore.save(provider, secret) },
                onRemoveKey = keyStore::remove,
                onAddItem = { kind, text, reminderAt ->
                    require(text.isNotBlank()) { "Enter a note or task first." }
                    if (reminderAt != null) {
                        require(reminderAt > System.currentTimeMillis()) {
                            "Choose a reminder time in the future."
                        }
                    }
                    val id = organizer.add(kind, text.trim(), reminderAt)
                    if (reminderAt != null) {
                        if (Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        ReminderReceiver.schedule(this, id, text.trim(), reminderAt)
                    }
                    id
                },
                onSetDone = { item, done ->
                    organizer.setDone(item.id, done)
                    if (done) {
                        ReminderReceiver.cancel(this, item.id)
                    } else if (item.reminderAt != null && item.reminderAt > System.currentTimeMillis()) {
                        ReminderReceiver.schedule(this, item.id, item.text, item.reminderAt)
                    }
                },
                onDeleteItem = { item ->
                    ReminderReceiver.cancel(this, item.id)
                    organizer.delete(item.id)
                }
            )
        }
    }

    private fun importModel(uri: Uri) {
        val modelDirectory = File(filesDir, "models").apply { mkdirs() }
        val modelFile = File(modelDirectory, "somaflo-model.litertlm")
        try {
            val input = contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open the selected model file.")
            input.use { source -> modelFile.outputStream().use(source::copyTo) }
            preferences.edit().putString(MODEL_PATH_PREF, modelFile.absolutePath).apply()
            modelStatus.value = "Loading local model…"
            worker.execute {
                try {
                    assistant.loadModel(modelFile.absolutePath)
                    runOnUiThread { modelStatus.value = "Offline model ready" }
                } catch (error: Exception) {
                    preferences.edit().remove(MODEL_PATH_PREF).apply()
                    runOnUiThread {
                        modelStatus.value = "Model couldn't be loaded: ${error.message ?: "unsupported model"}"
                    }
                    modelFile.delete()
                }
            }
        } catch (error: Exception) {
            modelStatus.value = "Model import failed"
            android.widget.Toast.makeText(
                this,
                "Model import failed: ${error.message ?: "unknown error"}",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                ReminderReceiver.CHANNEL_ID,
                "Soma'flo reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    override fun onDestroy() {
        worker.shutdownNow()
        assistant.close()
        organizer.close()
        super.onDestroy()
    }

    private companion object {
        const val MODEL_PATH_PREF = "model_path"
        const val PROVIDER_PREF = "cloud_provider"
    }
}
