package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.WhitePure

@Composable
fun PinLockScreen(
  errorMessage: String?,
  onPinSubmitted: (String) -> Unit,
) {
  var pinInput by remember { mutableStateOf("") }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(DeepNavy, MidnightBlue, RoyalBlue, CobaltBlue)
          )
        )
        .safeDrawingPadding()
        .padding(horizontal = 24.dp, vertical = 20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(WhitePure.copy(alpha = 0.14f))
            .border(1.5.dp, SkyBlue.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = "قفل الحماية",
          tint = LuminousCyan,
          modifier = Modifier.size(36.dp),
        )
      }

      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineMedium,
        color = WhitePure,
      )

      Text(
        text = "أدخل كلمة المرور (4 - 6 أرقام) للوصول إلى تسجيلاتك",
        style = MaterialTheme.typography.bodyMedium,
        color = WhitePure.copy(alpha = 0.85f),
        textAlign = TextAlign.Center,
      )

      // PIN Dots (LTR for digits alignment)
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(vertical = 8.dp),
        ) {
          val dotCount = maxOf(4, pinInput.length).coerceAtMost(6)
          repeat(dotCount) { index ->
            val filled = index < pinInput.length
            val dotColor by
              animateColorAsState(
                targetValue = if (filled) SkyBlue else WhitePure.copy(alpha = 0.22f),
                label = "pinDot",
              )
            Box(
              modifier =
                Modifier
                  .size(16.dp)
                  .clip(CircleShape)
                  .background(dotColor)
                  .border(1.dp, WhitePure.copy(alpha = 0.45f), CircleShape)
            )
          }
        }
      }

      if (!errorMessage.isNullOrBlank()) {
        Text(
          text = errorMessage,
          color = Color(0xFFFFB4AB),
          style = MaterialTheme.typography.bodySmall,
          textAlign = TextAlign.Center,
        )
      } else {
        Spacer(modifier = Modifier.height(18.dp))
      }

      // Numeric Keypad (LTR so 1-2-3 is natural)
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val rows =
          listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("CLEAR", "0", "BACK"),
          )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          rows.forEach { row ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
              row.forEach { key ->
                when (key) {
                  "CLEAR" -> {
                    PinKeyButton(
                      label = "مسح",
                      isSecondary = true,
                      testTag = "pin_key_clear",
                      onClick = { pinInput = "" },
                    )
                  }
                  "BACK" -> {
                    Surface(
                      shape = CircleShape,
                      color = WhitePure.copy(alpha = 0.12f),
                      modifier =
                        Modifier
                          .size(68.dp)
                          .clip(CircleShape)
                          .clickable {
                            if (pinInput.isNotEmpty()) {
                              pinInput = pinInput.dropLast(1)
                            }
                          }
                          .testTag("pin_key_backspace"),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.AutoMirrored.Filled.Backspace,
                          contentDescription = "حذف رقم",
                          tint = WhitePure,
                        )
                      }
                    }
                  }
                  else -> {
                    PinKeyButton(
                      label = key,
                      isSecondary = false,
                      testTag = "pin_key_$key",
                      onClick = {
                        if (pinInput.length < 6) {
                          pinInput += key
                        }
                      },
                    )
                  }
                }
              }
            }
          }
        }
      }

      Button(
        onClick = {
          if (pinInput.length >= 4) {
            onPinSubmitted(pinInput)
          }
        },
        enabled = pinInput.length >= 4,
        shape = RoundedCornerShape(18.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = SkyBlue,
            contentColor = DeepNavy,
            disabledContainerColor = WhitePure.copy(alpha = 0.18f),
            disabledContentColor = WhitePure.copy(alpha = 0.5f),
          ),
        modifier =
          Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("pin_unlock_button"),
      ) {
        Text(
          text = "فتح التطبيق",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun PinKeyButton(
  label: String,
  isSecondary: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  Surface(
    shape = CircleShape,
    color = if (isSecondary) WhitePure.copy(alpha = 0.10f) else WhitePure.copy(alpha = 0.16f),
    modifier =
      Modifier
        .size(68.dp)
        .clip(CircleShape)
        .border(1.dp, WhitePure.copy(alpha = 0.18f), CircleShape)
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(
        text = label,
        color = WhitePure,
        fontSize = if (isSecondary) 14.sp else 24.sp,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
fun PinVerifyDialog(
  title: String,
  onDismiss: () -> Unit,
  onVerify: (pin: String, onError: (String) -> Unit) -> Unit,
) {
  var pin by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.Lock,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "هذا التسجيل محمي. أدخل كلمة المرور للمتابعة.",
          style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
          value = pin,
          onValueChange = {
            if (it.length <= 6 && it.all(Char::isDigit)) {
              pin = it
              errorText = null
            }
          },
          label = { Text("كلمة المرور") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          isError = errorText != null,
          supportingText = {
            errorText?.let { Text(text = it, color = CoralAlert) }
          },
          modifier = Modifier.fillMaxWidth().testTag("verify_pin_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (pin.length < 4) {
            errorText = "أدخل 4 أرقام على الأقل"
          } else {
            onVerify(pin) { msg -> errorText = msg }
          }
        },
        modifier = Modifier.testTag("verify_pin_confirm"),
      ) {
        Text("تأكيد")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("إلغاء")
      }
    },
  )
}

@Composable
fun SetPinDialog(
  isUpdating: Boolean,
  onDismiss: () -> Unit,
  onSavePin: (String) -> Unit,
) {
  var pin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }
  var showPin by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.Lock,
        contentDescription = null,
        tint = OceanBlue,
      )
    },
    title = {
      Text(
        text = if (isUpdating) "تغيير كلمة المرور" else "تعيين كلمة مرور للحماية",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "اختر رمزاً من 4 إلى 6 أرقام لحماية التطبيق والتسجيلات الخاصة بك.",
          style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
          value = pin,
          onValueChange = {
            if (it.length <= 6 && it.all(Char::isDigit)) {
              pin = it
              errorText = null
            }
          },
          label = { Text("كلمة المرور الجديدة") },
          singleLine = true,
          visualTransformation =
            if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          trailingIcon = {
            IconButton(
              onClick = { showPin = !showPin },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(
                imageVector = if (showPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = "إظهار أو إخفاء الرمز",
              )
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("new_pin_input"),
        )
        OutlinedTextField(
          value = confirmPin,
          onValueChange = {
            if (it.length <= 6 && it.all(Char::isDigit)) {
              confirmPin = it
              errorText = null
            }
          },
          label = { Text("تأكيد كلمة المرور") },
          singleLine = true,
          visualTransformation =
            if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          isError = errorText != null,
          supportingText = {
            errorText?.let { Text(text = it, color = CoralAlert) }
          },
          modifier = Modifier.fillMaxWidth().testTag("confirm_pin_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          when {
            pin.length < 4 -> errorText = "يجب أن تتكون كلمة المرور من 4 أرقام على الأقل"
            pin != confirmPin -> errorText = "كلمتا المرور غير متطابقتين"
            else -> onSavePin(pin)
          }
        },
        modifier = Modifier.testTag("save_pin_button"),
      ) {
        Text("حفظ كلمة المرور")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("إلغاء")
      }
    },
  )
}
