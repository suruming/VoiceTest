package com.suruming.voicetest

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.suruming.voicetest.ui.theme.ComposeTVTheme

class MainActivity : ComponentActivity() {
    private var recognizedTextState = mutableStateOf("")
    private var selectedLanguageState = mutableStateOf("zh-CN")
    private var isListeningState = mutableStateOf(false)
    private var partialResultState = mutableStateOf("")
    private var showDialogState = mutableStateOf(false)
    private var errorMessageState = mutableStateOf<String?>(null)

    private lateinit var speechRecognizer: SpeechRecognizer
    private var isSpeechRecognizerAvailable = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 检查语音识别服务是否可用
        isSpeechRecognizerAvailable = SpeechRecognizer.isRecognitionAvailable(this)

        if (isSpeechRecognizerAvailable) {
            // 初始化语音识别器
            try {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
                setupSpeechRecognizer()
            } catch (e: Exception) {
                isSpeechRecognizerAvailable = false
                errorMessageState.value = "语音识别初始化失败: ${e.message}"
            }
        } else {
            errorMessageState.value = "您的设备不支持语音识别功能"
        }

        setContent {
            ComposeTVTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        recognizedText = recognizedTextState.value,
                        selectedLanguage = selectedLanguageState.value,
                        onLanguageSelected = { selectedLanguageState.value = it },
                        isListening = isListeningState.value,
                        partialResult = partialResultState.value,
                        showDialog = showDialogState.value,
                        errorMessage = errorMessageState.value,
                        isSpeechRecognizerAvailable = isSpeechRecognizerAvailable,
                        onStartRecognition = { startCustomVoiceRecognition() },
                        onStopRecognition = { stopVoiceRecognition() },
                        onDismissError = { errorMessageState.value = null }
                    )
                }
            }
        }
    }

    private fun setupSpeechRecognizer() {
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningState.value = true
                showDialogState.value = true
                partialResultState.value = ""
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                // 可以用来更新UI显示音量变化
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListeningState.value = false
            }

            override fun onError(error: Int) {
                isListeningState.value = false
                showDialogState.value = false

                // 处理不同的错误码
                val errorMessage = when(error) {
                    SpeechRecognizer.ERROR_AUDIO -> "音频录制错误"
                    SpeechRecognizer.ERROR_CLIENT -> "客户端错误"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "权限不足"
                    SpeechRecognizer.ERROR_NETWORK -> "网络错误"
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "网络超时"
                    SpeechRecognizer.ERROR_NO_MATCH -> "没有匹配的结果"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "语音识别服务忙"
                    SpeechRecognizer.ERROR_SERVER -> "服务器错误"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "没有检测到语音输入"
                    else -> "未知错误: $error"
                }
                errorMessageState.value = errorMessage
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    recognizedTextState.value = matches[0]
                }
                isListeningState.value = false
                showDialogState.value = false
                partialResultState.value = ""
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    partialResultState.value = matches[0]
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun startCustomVoiceRecognition() {
        if (!isSpeechRecognizerAvailable) {
            errorMessageState.value = "语音识别功能不可用"
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLanguageState.value)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        }

        // 检查并请求录音权限
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED) {
            try {
                speechRecognizer.startListening(intent)
            } catch (e: Exception) {
                errorMessageState.value = "启动语音识别失败: ${e.message}"
            }
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.RECORD_AUDIO),
                1000
            )
        }
    }

    private fun stopVoiceRecognition() {
        if (isSpeechRecognizerAvailable) {
            speechRecognizer.stopListening()
        }
        isListeningState.value = false
        showDialogState.value = false
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        Log.d("MainActivity", "Key pressed: $keyCode")
        if (keyCode == KeyEvent.KEYCODE_SEARCH || keyCode == KeyEvent.KEYCODE_VOICE_ASSIST) {
            Log.d("MainActivity", "Search key pressed, language: ${selectedLanguageState.value}")
            if (isListeningState.value) {
                stopVoiceRecognition()
            } else {
                startCustomVoiceRecognition()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        Log.d("MainActivity", "Key released: $keyCode")
        return super.onKeyUp(keyCode, event)
    }
}

@Composable
fun MainScreen(
    recognizedText: String = "",
    selectedLanguage: String = "zh-CN",
    onLanguageSelected: (String) -> Unit,
    isListening: Boolean = false,
    partialResult: String = "",
    showDialog: Boolean = false,
    errorMessage: String? = null,
    isSpeechRecognizerAvailable: Boolean = true,
    onStartRecognition: () -> Unit,
    onStopRecognition: () -> Unit,
    onDismissError: () -> Unit
) {
    var localRecognizedText by remember { mutableStateOf(recognizedText) }

    // 使用 LaunchedEffect 更新本地状态
    LaunchedEffect(recognizedText) {
        if (recognizedText.isNotEmpty()) {
            localRecognizedText = recognizedText
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 语言选择按钮
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = { onLanguageSelected("zh-CN") },
                modifier = Modifier.padding(4.dp)
            ) {
                Text("简体中文${if (selectedLanguage == "zh-CN") "√" else ""}")
            }

            Button(
                onClick = { onLanguageSelected("zh-TW") },
                modifier = Modifier.padding(4.dp)
            ) {
                Text("繁體中文${if (selectedLanguage == "zh-TW") "√" else ""}")
            }

            Button(
                onClick = { onLanguageSelected("en-US") },
                modifier = Modifier.padding(4.dp)
            ) {
                Text("English${if (selectedLanguage == "en-US") "√" else ""}")
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // 语音识别按钮
        Button(
            onClick = onStartRecognition,
            modifier = Modifier.padding(8.dp),
            enabled = isSpeechRecognizerAvailable
        ) {
            Text("点击开始语音识别（或者按下语音键）")
        }

        if (!isSpeechRecognizerAvailable) {
            Text(
                text = "您的设备不支持语音识别功能",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(8.dp)
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // 识别结果显示
        Text(
            text = "识别结果: $localRecognizedText",
            fontSize = 18.sp,
            modifier = Modifier.padding(8.dp)
        )

        Text(
            text = "当前语言: $selectedLanguage",
            fontSize = 14.sp,
            modifier = Modifier.padding(8.dp)
        )
    }

    // 显示自定义语音识别对话框
    if (showDialog) {
        CustomVoiceRecognitionDialog(
            isListening = isListening,
            partialResults = partialResult,
            onClose = onStopRecognition
        )
    }

    // 显示错误消息
    if (errorMessage != null) {
        ErrorDialog(
            errorMessage = errorMessage,
            onDismiss = onDismissError
        )
    }
}

@Composable
fun ErrorDialog(
    errorMessage: String,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "错误",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(onClick = onDismiss) {
                    Text("确定")
                }
            }
        }
    }
}

@Composable
fun CustomVoiceRecognitionDialog(
    isListening: Boolean,
    partialResults: String,
    onClose: () -> Unit
) {
    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isListening) "正在聆听..." else "准备中...",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(24.dp))

                // 添加语音波形动画或指示器
                if (isListening) {
                    VoiceWaveAnimation()
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 显示部分识别结果
                if (partialResults.isNotEmpty()) {
                    Text(
                        text = partialResults,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(onClick = onClose) {
                    Text("取消")
                }
            }
        }
    }
}

@Composable
fun VoiceWaveAnimation() {
    Row(
        modifier = Modifier.height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        for (i in 0 until 5) {
            val infiniteTransition = rememberInfiniteTransition(label = "waveTransition")
            val height by infiniteTransition.animateFloat(
                initialValue = 10f,
                targetValue = 40f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, delayMillis = i * 100),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "waveHeight"
            )

            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(6.dp)
                    .height(height.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}