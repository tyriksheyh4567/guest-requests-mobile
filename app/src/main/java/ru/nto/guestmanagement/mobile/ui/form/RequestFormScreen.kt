package ru.nto.guestmanagement.mobile.ui.form

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.CreateRequestBody
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

@Composable
fun RequestFormScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onCreated: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val requestsApi = remember(container) { RequestsApi(container.httpClient) }

    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var organization by rememberSaveable { mutableStateOf("") }
    var purpose by rememberSaveable { mutableStateOf("") }
    var dateText by rememberSaveable { mutableStateOf("") }
    var startTimeText by rememberSaveable { mutableStateOf("") }
    var endTimeText by rememberSaveable { mutableStateOf("") }

    var hasAttemptedSubmit by rememberSaveable { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submissionResult by remember { mutableStateOf<String?>(null) }

    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT)
    }
    val timeFormatter = remember {
        DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)
    }
    val apiDateTimeFormatter = remember {
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:00")
    }

    fun getCurrentLocalDateTime(): LocalDateTime {
        val rawNow: Any = container.timeProvider.now()
        return when (rawNow) {
            is LocalDateTime -> rawNow
            is Instant -> LocalDateTime.ofInstant(rawNow, ZoneId.systemDefault())
            is Long -> LocalDateTime.ofInstant(Instant.ofEpochMilli(rawNow), ZoneId.systemDefault())
            else -> LocalDateTime.now()
        }
    }

    fun validateFields(): ValidationState {
        val parsedDate = runCatching { LocalDate.parse(dateText, dateFormatter) }.getOrNull()
        val parsedStart = runCatching { LocalTime.parse(startTimeText, timeFormatter) }.getOrNull()
        val parsedEnd = runCatching { LocalTime.parse(endTimeText, timeFormatter) }.getOrNull()
        val now = getCurrentLocalDateTime()

        val trimmedFullName = fullName.trim()
        val trimmedPhone = phone.trim()
        val trimmedOrganization = organization.trim()
        val trimmedPurpose = purpose.trim()
        val fullNameErr = if (trimmedFullName.length !in 5..150) "Введите от 5 до 150 символов" else null
        val phoneErr = if (!Regex("^\\+7\\d{10}$").matches(trimmedPhone)) "Формат: +7 и 10 цифр" else null
        val orgErr = if (trimmedOrganization.length > 150) "Не более 150 символов" else null
        val purposeErr = if (trimmedPurpose.length !in 5..200) "Введите от 5 до 200 символов" else null

        val dateErr = when {
            dateText.isBlank() -> "Укажите дату (ДД.ММ.ГГГГ)"
            parsedDate == null -> "Некорректная дата (ДД.ММ.ГГГГ)"
            else -> null
        }

        val startErr = when {
            startTimeText.isBlank() -> "Укажите время начала (ЧЧ:ММ)"
            parsedStart == null -> "Некорректное время (ЧЧ:ММ)"
            parsedDate != null && LocalDateTime.of(parsedDate, parsedStart)
                .isBefore(now) -> "Время начала не может быть раньше текущего времени"

            else -> null
        }

        val endErr = when {
            endTimeText.isBlank() -> "Укажите время окончания (ЧЧ:ММ)"
            parsedEnd == null -> "Некорректное время (ЧЧ:ММ)"
            parsedStart != null && !parsedEnd.isAfter(parsedStart) -> "Время окончания должно быть позже начала"

            else -> null
        }

        return ValidationState(
            parsedDate = parsedDate,
            parsedStart = parsedStart,
            parsedEnd = parsedEnd,
            fullNameError = fullNameErr,
            phoneError = phoneErr,
            organizationError = orgErr,
            purposeError = purposeErr,
            dateError = dateErr,
            startError = startErr,
            endError = endErr
        )
    }

    val validation = validateFields()

    val displayedFullNameError = if (hasAttemptedSubmit) validation.fullNameError else null
    val displayedPhoneError = if (hasAttemptedSubmit) validation.phoneError else null
    val displayedOrgError = if (hasAttemptedSubmit) validation.organizationError else null
    val displayedPurposeError = if (hasAttemptedSubmit) validation.purposeError else null
    val displayedDateError = if (hasAttemptedSubmit) validation.dateError else null
    val displayedStartError = if (hasAttemptedSubmit) validation.startError else null
    val displayedEndError = if (hasAttemptedSubmit) validation.endError else null

    if (submissionResult != null) {
        AlertDialog(
            onDismissRequest = { submissionResult = null },
            title = { Text("Результат отправки") },
            text = {
                Text(
                    submissionResult.orEmpty(),
                    modifier = Modifier.testTag(TestIds.FORM_ERROR_COMMON),
                )
            },
            confirmButton = {
                TextButton(onClick = { submissionResult = null }) {
                    Text("Понятно")
                }
            },
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(), color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Создание заявки", style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("ФИО") },
                isError = displayedFullNameError != null,
                supportingText = displayedFullNameError?.let { msg -> { Text(msg, modifier = Modifier.testTag(TestIds.FORM_ERROR_FULL_NAME)) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_FULL_NAME)
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Телефон") },
                isError = displayedPhoneError != null,
                supportingText = displayedPhoneError?.let { msg -> { Text(msg, modifier = Modifier.testTag(TestIds.FORM_ERROR_PHONE)) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_PHONE)
            )

            OutlinedTextField(
                value = organization,
                onValueChange = { organization = it },
                label = { Text("Организация") },
                isError = displayedOrgError != null,
                supportingText = displayedOrgError?.let { msg -> { Text(msg, modifier = Modifier.testTag(TestIds.FORM_ERROR_ORGANIZATION)) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_ORGANIZATION)
            )

            OutlinedTextField(
                value = purpose,
                onValueChange = { purpose = it },
                label = { Text("Цель") },
                isError = displayedPurposeError != null,
                supportingText = displayedPurposeError?.let { msg -> { Text(msg, modifier = Modifier.testTag(TestIds.FORM_ERROR_PURPOSE)) } },
                minLines = 2,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_PURPOSE)
            )

            OutlinedTextField(
                value = dateText,
                onValueChange = {
                    if (it.length <= 10) {
                        dateText = it
                    }
                },
                label = { Text("Дата") },
                placeholder = { Text("ДД.ММ.ГГГГ") },
                isError = displayedDateError != null,
                supportingText = {
                    if (displayedDateError != null) {
                        Text(
                            text = displayedDateError, modifier = Modifier.testTag("form_error_date")
                        )
                    } else {
                        Text("Формат: ДД.ММ.ГГГГ")
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth().testTag(TestIds.FORM_DATE)
            )

            Row(
                modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = startTimeText,
                    onValueChange = {
                        if (it.length <= 5) {
                            startTimeText = it
                        }
                    },
                    label = { Text("Время начала") },
                    placeholder = { Text("ЧЧ:ММ") },
                    isError = displayedStartError != null,
                    supportingText = {
                        if (displayedStartError != null) {
                            Text(
                                text = displayedStartError, modifier = Modifier.testTag("form_error_validFrom")
                            )
                        } else {
                            Text("Формат: ЧЧ:ММ")
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.weight(1f).testTag(TestIds.FORM_TIME_FROM)
                )

                OutlinedTextField(
                    value = endTimeText,
                    onValueChange = {
                        if (it.length <= 5) {
                            endTimeText = it
                        }
                    },
                    label = { Text("Время окончания") },
                    placeholder = { Text("ЧЧ:ММ") },
                    isError = displayedEndError != null,
                    supportingText = {
                        if (displayedEndError != null) {
                            Text(
                                text = displayedEndError, modifier = Modifier.testTag("form_error_validTo")
                            )
                        } else {
                            Text("Формат: ЧЧ:ММ")
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.weight(1f).testTag(TestIds.FORM_TIME_TO)
                )
            }

            if (isSubmitting) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp), contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.testTag("form_loading")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onBack,
                    enabled = !isSubmitting,
                    modifier = Modifier.weight(1f).testTag(TestIds.FORM_BACK),
                ) {
                    Text("Назад")
                }

                Button(
                    onClick = {
                        if (isSubmitting) return@Button
                        hasAttemptedSubmit = true

                        val currentValidation = validateFields()
                        if (currentValidation.isValid) {
                            isSubmitting = true
                            val validFromStr = LocalDateTime.of(
                                currentValidation.parsedDate!!, currentValidation.parsedStart!!
                            ).format(apiDateTimeFormatter)
                            val validToStr = LocalDateTime.of(
                                currentValidation.parsedDate, currentValidation.parsedEnd!!
                            ).format(apiDateTimeFormatter)

                            scope.launch {
                                try {
                                    val code = container.session.current() ?: ""
                                    val result = requestsApi.create(
                                        code, CreateRequestBody(
                                            fullName = fullName.trim(),
                                            phone = phone.trim(),
                                            organization = organization.trim().ifEmpty { null },
                                            purpose = purpose.trim(),
                                            validFrom = validFromStr,
                                            validTo = validToStr
                                        )
                                    )
                                    when (result) {
                                        is ApiResult.Success -> onCreated()
                                        ApiResult.Unauthorized -> {
                                            submissionResult = "Сессия завершена"
                                            onSessionExpired()
                                        }
                                        is ApiResult.Conflict -> submissionResult =
                                            if (result.message == "Duplicate request") "На это время уже есть заявка для указанного телефона"
                                            else result.message ?: "Заявку не удалось отправить"
                                        is ApiResult.FieldErrors -> submissionResult =
                                            result.errors.entries.joinToString("\n") { (field, message) -> "$field: $message" }
                                        is ApiResult.Failure -> submissionResult = result.message ?: "Заявку не удалось отправить"
                                        ApiResult.Network -> submissionResult = "Нет связи с сервером. Проверьте подключение и повторите попытку."
                                        ApiResult.NotFound -> submissionResult = "Заявка или сотрудник не найдены"
                                    }
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier.weight(1f).testTag(TestIds.FORM_SUBMIT),
                ) {
                    Text("Отправить")
                }
            }
        }
    }
}

private data class ValidationState(
    val parsedDate: LocalDate?,
    val parsedStart: LocalTime?,
    val parsedEnd: LocalTime?,
    val fullNameError: String?,
    val phoneError: String?,
    val organizationError: String?,
    val purposeError: String?,
    val dateError: String?,
    val startError: String?,
    val endError: String?,
) {
    val isValid: Boolean
        get() = fullNameError == null && phoneError == null && organizationError == null && purposeError == null && dateError == null && startError == null && endError == null
}
