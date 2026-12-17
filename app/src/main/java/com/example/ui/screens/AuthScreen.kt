package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.telegram.TelegramAuthState
import com.example.ui.theme.AyuEmerald
import com.example.ui.theme.LocalNekoAyuColors
import com.example.ui.theme.MonoFontFamily
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnStatusSnapshot
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AuthScreen(
    authState: TelegramAuthState,
    vpnStatus: VpnStatusSnapshot = VpnStatusSnapshot(),
    onSubmitPhone: (String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onRequestQrLogin: () -> Unit,
    onCancelQrLogin: () -> Unit,
    onOpenProxyManager: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val extended = LocalNekoAyuColors.current
    val scrollState = rememberScrollState()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isVpnOn = vpnStatus.state == VpnConnectionState.CONNECTED
                    TextButton(
                        onClick = onOpenProxyManager,
                        modifier = Modifier.testTag("auth_proxy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = if (isVpnOn) AyuEmerald else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = if (isVpnOn) "VPN активен" else "VPN и Прокси",
                            color = if (isVpnOn) AyuEmerald else MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("auth_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (extended.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Переключить тему"
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Card(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(164.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_nekoayu_hero_1797496398142),
                                contentDescription = "NekoAyu клиент Telegram",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.25f))
                                    .padding(18.dp),
                                contentAlignment = Alignment.BottomStart
                            ) {
                                Column {
                                    Text(
                                        text = "NekoAyu",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Nekogram UI • Приватность AyuGram • TDLib",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            when (authState) {
                                TelegramAuthState.Initializing -> {
                                    Spacer(Modifier.height(16.dp))
                                    CircularProgressIndicator()
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        text = "Инициализация движка TDLib...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(16.dp))
                                }

                                TelegramAuthState.MissingApiCredentials -> {
                                    MissingCredentialsSection()
                                }

                                is TelegramAuthState.WaitPhoneNumber -> {
                                    PhoneEntrySection(
                                        errorMessage = authState.errorMessage,
                                        onSubmitPhone = onSubmitPhone,
                                        onRequestQrLogin = onRequestQrLogin
                                    )
                                }

                                is TelegramAuthState.WaitCode -> {
                                    CodeEntrySection(
                                        phoneNumber = authState.phoneNumber,
                                        codeLength = authState.codeLength,
                                        errorMessage = authState.errorMessage,
                                        onSubmitCode = onSubmitCode,
                                        onBackToPhone = onCancelQrLogin
                                    )
                                }

                                is TelegramAuthState.WaitPassword -> {
                                    PasswordEntrySection(
                                        passwordHint = authState.passwordHint,
                                        errorMessage = authState.errorMessage,
                                        onSubmitPassword = onSubmitPassword
                                    )
                                }

                                is TelegramAuthState.WaitQrCode -> {
                                    QrCodeSection(
                                        link = authState.link,
                                        errorMessage = authState.errorMessage,
                                        onCancelQr = onCancelQrLogin
                                    )
                                }

                                is TelegramAuthState.Error -> {
                                    Text(
                                        text = "Ошибка подключения",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = authState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                TelegramAuthState.Ready -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingCredentialsSection() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Требуются TELEGRAM_API_ID и TELEGRAM_API_HASH",
                style = MaterialTheme.typography.titleMedium
            )
        }
        Text(
            text = "Для реального подключения к серверам Telegram через TDLib укажите собственные ключи приложения:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("1. Откройте my.telegram.org → API development tools", style = MaterialTheme.typography.bodyMedium)
                Text("2. Скопируйте api_id и api_hash", style = MaterialTheme.typography.bodyMedium)
                Text("3. Добавьте их в панель Secrets в AI Studio:", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "TELEGRAM_API_ID\nTELEGRAM_API_HASH",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun PhoneEntrySection(
    errorMessage: String?,
    onSubmitPhone: (String) -> Unit,
    onRequestQrLogin: () -> Unit
) {
    var phone by rememberSaveable { mutableStateOf("+") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Вход в Telegram",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "Введите номер телефона в международном формате, чтобы подключиться к вашему аккаунту.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Номер телефона") },
            placeholder = { Text("+7 999 000 00 00") },
            leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmitPhone(phone) }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("phone_input")
        )

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Button(
            onClick = { onSubmitPhone(phone) },
            enabled = phone.length >= 6,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("submit_phone_button")
        ) {
            Text("Продолжить")
            Spacer(Modifier.size(8.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }

        OutlinedButton(
            onClick = onRequestQrLogin,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("qr_login_button")
        ) {
            Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
            Text("Войти по QR-коду")
        }
    }
}

@Composable
private fun CodeEntrySection(
    phoneNumber: String,
    codeLength: Int,
    errorMessage: String?,
    onSubmitCode: (String) -> Unit,
    onBackToPhone: () -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Код подтверждения",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "Мы отправили код на $phoneNumber в приложение Telegram или по SMS.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = code,
            onValueChange = { if (it.length <= codeLength + 2) code = it },
            label = { Text("Код ($codeLength цифр)") },
            leadingIcon = { Icon(Icons.Outlined.VpnKey, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmitCode(code) }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("code_input")
        )

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Button(
            onClick = { onSubmitCode(code) },
            enabled = code.length >= 4,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("submit_code_button")
        ) {
            Text("Подтвердить код")
        }

        TextButton(
            onClick = onBackToPhone,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Изменить номер")
        }
    }
}

@Composable
private fun PasswordEntrySection(
    passwordHint: String,
    errorMessage: String?,
    onSubmitPassword: (String) -> Unit
) {
    var password by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Облачный пароль (2FA)",
            style = MaterialTheme.typography.titleLarge
        )
        if (passwordHint.isNotBlank()) {
            Text(
                text = "Подсказка: $passwordHint",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Пароль") },
            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmitPassword(password) }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("password_input")
        )

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Button(
            onClick = { onSubmitPassword(password) },
            enabled = password.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("submit_password_button")
        ) {
            Text("Войти")
        }
    }
}

@Composable
private fun QrCodeSection(
    link: String,
    errorMessage: String?,
    onCancelQr: () -> Unit
) {
    val qrBitmap by produceState<Bitmap?>(initialValue = null, key1 = link) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                val size = 512
                val matrix = QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, size, size)
                val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
                for (x in 0 until size) {
                    for (y in 0 until size) {
                        bmp.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
                    }
                }
                bmp
            }.getOrNull()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Быстрый вход по QR-коду",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "На другом устройстве откройте Telegram → Настройки → Устройства → Подключить устройство.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            tonalElevation = 2.dp,
            modifier = Modifier.size(216.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                val bmp = qrBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "QR-код для входа в Telegram",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                    )
                } else {
                    CircularProgressIndicator()
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        OutlinedButton(
            onClick = onCancelQr,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("cancel_qr_button")
        ) {
            Text("Войти по номеру телефона")
        }
    }
}
