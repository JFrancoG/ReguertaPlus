package com.reguerta.user.presentation.bylaws

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.reguerta.user.R
import com.reguerta.user.domain.bylaws.BylawsAssistantCapability
import com.reguerta.user.domain.bylaws.BylawsAssistantStatus
import com.reguerta.user.presentation.root.BylawsAnswerNotice
import com.reguerta.user.presentation.root.BylawsAnswerNoticeKind
import com.reguerta.user.presentation.root.BylawsAnswerResult
import com.reguerta.user.presentation.root.BylawsCitation
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaCard
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun BylawsRoute(
    queryInput: String,
    answerResult: BylawsAnswerResult?,
    assistantCapability: BylawsAssistantCapability,
    isLoading: Boolean,
    onQueryChanged: (String) -> Unit,
    onAsk: () -> Unit,
    onClear: () -> Unit,
    onCancel: () -> Unit,
    onPrepareModel: () -> Unit,
    onRetryCapability: () -> Unit,
    isDevelopBuild: Boolean,
    answerNotice: BylawsAnswerNotice? = null,
    onDismissAnswerNotice: (BylawsAnswerNotice) -> Unit = {},
) {
    var isPdfViewerVisible by rememberSaveable { mutableStateOf(false) }
    var isPdfOpenFailureVisible by rememberSaveable { mutableStateOf(false) }
    val currentOnCancel by rememberUpdatedState(onCancel)
    val isSendEnabled = queryInput.isNotBlank() && !isLoading
    val spacing = ReguertaThemeTokens.spacing

    DisposableEffect(Unit) {
        onDispose { currentOnCancel() }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = stringResource(R.string.bylaws_subtitle),
            style = MaterialTheme.typography.bodyMedium,
        )

        ReguertaButton(
            label = stringResource(R.string.bylaws_open_pdf_action),
            onClick = { isPdfViewerVisible = true },
            modifier = Modifier.align(Alignment.CenterHorizontally),
            variant = ReguertaButtonVariant.PRIMARY,
            fullWidth = false,
        )

        when (assistantCapability.status) {
            BylawsAssistantStatus.CHECKING -> BylawsProgressStatus(
                message = stringResource(R.string.bylaws_capability_checking),
            )

            BylawsAssistantStatus.DOWNLOADABLE -> {
                Text(
                    text = stringResource(R.string.bylaws_model_downloadable),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = onPrepareModel) {
                    Text(stringResource(R.string.bylaws_prepare_model_action))
                }
            }

            BylawsAssistantStatus.DOWNLOADING -> {
                BylawsProgressStatus(
                    message = stringResource(R.string.bylaws_model_downloading),
                )
                if (isDevelopBuild) {
                    TextButton(onClick = onRetryCapability) {
                        Text(stringResource(R.string.bylaws_retry_capability_action))
                    }
                }
            }

            BylawsAssistantStatus.UNAVAILABLE -> {
                Text(
                    text = stringResource(R.string.bylaws_pdf_only_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (isDevelopBuild && assistantCapability.canRetry) {
                    TextButton(onClick = onRetryCapability) {
                        Text(stringResource(R.string.bylaws_retry_capability_action))
                    }
                }
            }

            BylawsAssistantStatus.AVAILABLE -> {
                val questionLabel = stringResource(R.string.bylaws_input_label)
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(R.string.bylaws_question_heading),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.bylaws_language_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = queryInput,
                        onValueChange = onQueryChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = questionLabel },
                        placeholder = { Text(stringResource(R.string.bylaws_input_placeholder)) },
                        minLines = 3,
                        maxLines = 6,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(20.dp),
                        trailingIcon = {
                            Box(modifier = Modifier.size(48.dp))
                        },
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 4.dp, bottom = 4.dp)
                            .size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            IconButton(
                                onClick = onAsk,
                                enabled = isSendEnabled,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.bylaws_ask_action),
                                    modifier = Modifier.size(27.dp),
                                    tint = if (isSendEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        answerResult?.let { result ->
            HorizontalDivider()
            BylawsAnswerSection(
                result = result,
                onClear = onClear,
                isDevelopBuild = isDevelopBuild,
            )
        }
    }

    if (isPdfViewerVisible) {
        BylawsPdfViewerDialog(
            onDismissRequest = { isPdfViewerVisible = false },
            onOpenFailure = {
                isPdfViewerVisible = false
                isPdfOpenFailureVisible = true
            },
        )
    } else if (isPdfOpenFailureVisible) {
        BylawsFeedbackDialog(
            type = ReguertaDialogType.ERROR,
            title = R.string.bylaws_pdf_open_failure_title,
            message = R.string.bylaws_pdf_open_failure_message,
            onDismiss = { isPdfOpenFailureVisible = false },
        )
    } else if (answerNotice != null) {
        val (title, message) = when (answerNotice.kind) {
            BylawsAnswerNoticeKind.NO_ANSWER ->
                R.string.bylaws_no_answer_dialog_title to R.string.bylaws_no_answer_dialog_message
            BylawsAnswerNoticeKind.UNUSABLE_GENERATION ->
                R.string.bylaws_unusable_generation_dialog_title to R.string.bylaws_unusable_generation_dialog_message
            BylawsAnswerNoticeKind.GENERATION_FAILURE ->
                R.string.bylaws_generation_failure_dialog_title to R.string.bylaws_generation_failure_dialog_message
        }
        BylawsFeedbackDialog(
            type = if (answerNotice.kind == BylawsAnswerNoticeKind.GENERATION_FAILURE) {
                ReguertaDialogType.ERROR
            } else {
                ReguertaDialogType.INFO
            },
            title = title,
            message = message,
            onDismiss = { onDismissAnswerNotice(answerNotice) },
        )
    }
}

@Composable
private fun BylawsFeedbackDialog(
    type: ReguertaDialogType,
    @StringRes title: Int,
    @StringRes message: Int,
    onDismiss: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        keyboard?.hide()
        focusManager.clearFocus()
    }

    ReguertaDialog(
        type = type,
        title = stringResource(title),
        message = stringResource(message),
        primaryAction = ReguertaDialogAction(
            label = stringResource(R.string.common_action_close),
            onClick = onDismiss,
        ),
        onDismissRequest = onDismiss,
    )
}

@Composable
private fun BylawsProgressStatus(message: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            strokeWidth = 2.dp,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun BylawsAnswerSection(
    result: BylawsAnswerResult,
    onClear: () -> Unit,
    isDevelopBuild: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.bylaws_answer_title),
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(onClick = onClear) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.common_action_clear),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
        Text(
            text = result.answer,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = stringResource(R.string.bylaws_answer_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (result.citations.isNotEmpty()) {
            Text(
                text = stringResource(R.string.bylaws_sources_title),
                style = MaterialTheme.typography.titleMedium,
            )
            result.citations.forEach { citation ->
                BylawsCitationCard(citation = citation)
            }
        }
        if (isDevelopBuild) {
            Text(
                text = stringResource(R.string.bylaws_develop_details_title),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = stringResource(
                    R.string.bylaws_develop_diagnostics_format,
                    result.diagnostics.modelId
                        ?: stringResource(R.string.bylaws_diagnostics_unknown_model),
                    result.diagnostics.inputTokenCount,
                    result.diagnostics.evidence.joinToString(", ") { evidence ->
                        "${evidence.chunkId}: ${String.format(Locale.ROOT, "%.2f", evidence.score)}"
                    }.ifBlank { "—" },
                ),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun BylawsCitationCard(citation: BylawsCitation) {
    val colors = MaterialTheme.colorScheme
    ReguertaCard(
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceVariant.copy(alpha = 0.25f).compositeOver(colors.surface),
            contentColor = colors.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs),
        ) {
            Text(
                text = citation.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = if (citation.pageStart == citation.pageEnd) {
                    stringResource(R.string.bylaws_citation_page_format, citation.pageStart)
                } else {
                    stringResource(
                        R.string.bylaws_citation_page_range_format,
                        citation.pageStart,
                        citation.pageEnd,
                    )
                },
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.bylaws_citation_excerpt_format, citation.excerpt),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BylawsPdfViewerDialog(
    onDismissRequest: () -> Unit,
    onOpenFailure: () -> Unit,
) {
    val context = LocalContext.current
    val currentOnOpenFailure by rememberUpdatedState(onOpenFailure)
    val loadedPages by produceState<List<BylawsRenderedPage>?>(null, context) {
        try {
            value = withContext(Dispatchers.IO) {
                loadBylawsPdfPages(context)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            currentOnOpenFailure()
        }
    }

    val renderedPages = loadedPages
    DisposableEffect(renderedPages) {
        onDispose {
            renderedPages?.forEach { page ->
                if (!page.bitmap.isRecycled) {
                    page.bitmap.recycle()
                }
            }
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
        ),
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(text = stringResource(R.string.bylaws_title)) },
                    navigationIcon = {
                        IconButton(onClick = onDismissRequest) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_action_back),
                            )
                        }
                    },
                )
            },
            modifier = Modifier.safeDrawingPadding(),
        ) { paddingValues ->
            if (renderedPages == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(paddingValues)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    Text(
                        text = stringResource(R.string.bylaws_ask_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(paddingValues)
                        .statusBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(renderedPages) { page ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.bylaws_pdf_page_format,
                                    page.number,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Image(
                                bitmap = page.bitmap.asImageBitmap(),
                                contentDescription = stringResource(
                                    R.string.bylaws_pdf_page_content_description,
                                    page.number,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class BylawsRenderedPage(
    val number: Int,
    val bitmap: Bitmap,
)

private fun renderBylawsPdfPages(pdfFile: File): List<BylawsRenderedPage> {
    val fileDescriptor = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)

    return fileDescriptor.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            buildList(capacity = renderer.pageCount) {
                for (pageIndex in 0 until renderer.pageCount) {
                    renderer.openPage(pageIndex).use { page ->
                        val bitmap = Bitmap.createBitmap(
                            page.width,
                            page.height,
                            Bitmap.Config.ARGB_8888,
                        )
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        add(
                            BylawsRenderedPage(
                                number = pageIndex + 1,
                                bitmap = bitmap,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Throws(IOException::class)
@Synchronized
private fun loadBylawsPdfPages(context: Context): List<BylawsRenderedPage> {
    val bylawsDir = File(context.cacheDir, "bylaws").apply { mkdirs() }
    val pdfFile = File(bylawsDir, "reguerta-estatutos.pdf")
    try {
        if (!pdfFile.exists()) {
            context.assets.open("bylaws/reguerta-estatutos.pdf").use { input ->
                pdfFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        return renderBylawsPdfPages(pdfFile)
    } catch (exception: Exception) {
        // A later open can retry with a fresh copy from the bundled asset.
        pdfFile.delete()
        throw exception
    }
}
