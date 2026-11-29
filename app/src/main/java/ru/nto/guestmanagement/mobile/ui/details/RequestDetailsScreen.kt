package ru.nto.guestmanagement.mobile.ui.details

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestDetails
import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestDetailsScreen(
    container: AppContainer,
    requestId: Long,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val requestsApi = remember(container.httpClient) { RequestsApi(container.httpClient) }

    var details by remember { mutableStateOf<RequestDetails?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var offlineError by remember { mutableStateOf<String?>(null) }
    var cancelError by remember { mutableStateOf<String?>(null) }

    var showCancelDialog by remember { mutableStateOf(false) }
    var isCancelling by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    fun loadDetails() {
        scope.launch {
            isLoading = true
            val code = container.session.current()
            if (code == null) {
                isLoading = false
                onSessionExpired()
                return@launch
            }
            when (val result = requestsApi.get(code, requestId)) {
                is ApiResult.Success -> {
                    details = result.value
                    loadError = null
                    offlineError = null
                }
                is ApiResult.Unauthorized -> {
                    container.session.clear()
                    onSessionExpired()
                }
                ApiResult.Network -> if (details == null) loadError = "Нет связи" else offlineError = "Нет связи"
                ApiResult.NotFound -> if (details == null) loadError = "Заявка не найдена" else offlineError = "Заявка не найдена"
                else -> if (details == null) loadError = "Не удалось загрузить заявку" else offlineError = "Нет связи"
            }
            isLoading = false
        }
    }

    LaunchedEffect(requestId) {
        loadDetails()
    }

    fun cancelRequest() {
        scope.launch {
            isCancelling = true
            val code = container.session.current()
            if (code == null) {
                isCancelling = false
                onSessionExpired()
                return@launch
            }
            when (val result = requestsApi.cancel(code, requestId)) {
                is ApiResult.Success -> {
                    details = result.value
                    cancelError = null
                }
                is ApiResult.Unauthorized -> {
                    container.session.clear()
                    onSessionExpired()
                }
                is ApiResult.Conflict -> {
                    cancelError = "Заявка уже рассмотрена"
                    loadDetails()
                }
                ApiResult.Network -> cancelError = "Нет связи"
                else -> cancelError = "Не удалось отменить заявку"
            }
            isCancelling = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Заявка #$requestId") }, navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag(TestIds.DETAILS_BACK)) {
                    Text(
                        text = "←",
                        modifier = Modifier.semantics { contentDescription = "Назад" }
                    )
                }
            }, actions = {
                IconButton(onClick = { loadDetails() }, modifier = Modifier.testTag(TestIds.DETAILS_REFRESH)) {
                    Text(
                        text = "↻",
                        modifier = Modifier.semantics { contentDescription = "Обновить" }
                    )
                }
            })
        }) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (details == null && isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            } else if (details != null) {
                val item = details!!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DetailRow(label = "ID", value = item.id.toString(), tag = TestIds.DETAILS_ID)
                            DetailRow(label = "Статус", value = item.status.name, isBold = true, tag = TestIds.DETAILS_STATUS)
                            DetailRow(label = "ФИО", value = item.fullName, tag = TestIds.DETAILS_NAME)
                            DetailRow(label = "Телефон", value = item.phone, tag = TestIds.DETAILS_PHONE)

                            if (!item.organization.isNullOrBlank()) {
                                DetailRow(label = "Организация", value = item.organization, tag = TestIds.DETAILS_ORGANIZATION)
                            }

                            DetailRow(label = "Цель визита", value = item.purpose, tag = TestIds.DETAILS_PURPOSE)
                            DetailRow(label = "Начало", value = formatDateTime(item.validFrom), tag = TestIds.DETAILS_VALID_FROM)
                            DetailRow(label = "Окончание", value = formatDateTime(item.validTo), tag = TestIds.DETAILS_VALID_TO)
                            DetailRow(label = "Создана", value = formatDateTime(item.createdAt), tag = TestIds.DETAILS_CREATED_AT)
                            DetailRow(label = "Изменена", value = formatDateTime(item.updatedAt), tag = TestIds.DETAILS_UPDATED_AT)
                        }
                    }

                    if (item.status == RequestStatus.REJECTED) {
                        Card(
                            modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Комментарий охраны",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(text = item.comment?.takeIf { it.isNotBlank() } ?: "Не указан",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }

                    if (item.status == RequestStatus.PENDING) {
                        Button(
                            onClick = { showCancelDialog = true },
                            enabled = !isCancelling,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isCancelling) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onError
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Отменить заявку")
                        }
                    }
                }
            }
        }
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Подтверждение отмены") },
            text = { Text("Вы действительно хотите отменить заявку #$requestId?") },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelDialog = false
                        cancelRequest()
                    }, colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Отменить заявку")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text("Назад")
                }
            })
    }
}

@Composable
private fun DetailRow(
    label: String, value: String, isBold: Boolean = false, tag: String? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            modifier = if (tag == null) Modifier else Modifier.testTag(tag),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

private val outputFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

private fun formatDateTime(rawDate: String): String {
    return try {
        val instant = Instant.parse(rawDate)
        LocalDateTime.ofInstant(instant, ZoneId.systemDefault()).format(outputFormatter)
    } catch (e: Exception) {
        try {
            LocalDateTime.parse(rawDate).format(outputFormatter)
        } catch (e2: Exception) {
            rawDate
        }
    }
}
