package com.example.sample.storage.documentDetailScreen

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import com.example.sample.common.AppMessages
import com.example.sample.common.VaultAlertDialog
import com.example.sample.common.ErrorState
import com.example.sample.common.LoadingState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import com.example.sample.common.VaultSnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.sample.navigation.SetTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sample.navigation.Destinations
import com.example.sample.navigation.LocalBackStack
import com.example.sample.storage.data.VaultDocumentEntity
import com.example.sample.storage.documentsListingScreen.CategoryRow
import com.example.sample.storage.documentsListingScreen.OtherCategory
import com.example.sample.storage.documentsListingScreen.SaveCategories
import com.example.sample.storage.formatFileSize
import com.example.sample.storage.loadDocumentPreview
import com.example.sample.storage.overwriteTextDocument
import com.example.sample.storage.readTextDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel

@Composable
fun DocumentDetailScreen(
    id: String,
    viewModel: DocumentDetailViewModel = koinViewModel()
) {
    val backStack = LocalBackStack.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(id) {
        viewModel.loadDocument(id)
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
            when (val state = uiState) {
                is DocumentDetailUiState.Loading -> {
                    LoadingState(title = "Loading Document Details...")
                }

                is DocumentDetailUiState.Error -> {
                    ErrorState(
                        title = "Error Loading Document",
                        description = state.message,
                        image = Icons.AutoMirrored.Filled.InsertDriveFile,
                        onRetry = { viewModel.loadDocument(id) },
                        onBack = { backStack.removeLastOrNull() }
                    )
                }

                is DocumentDetailUiState.Success -> {
                    DocumentDetailContent(
                        doc = state.document,
                        onUpdateName = { newName, category, sizeBytes ->
                            val current = state.document
                            val nameChanged = newName != current.name
                            val categoryChanged = category != current.category
                            val message = when {
                                sizeBytes != null -> "Note updated"
                                nameChanged && categoryChanged -> "Document updated"
                                categoryChanged -> "Category updated"
                                else -> "Document name updated"
                            }
                            viewModel.updateDocumentName(id, newName, category, sizeBytes, onSuccess = {
                                scope.launch { snackbarHostState.showSnackbar(message) }
                            })
                        },
                        onDelete = {
                            viewModel.deleteDocument(id, onSuccess = {
                                AppMessages.show("Document deleted")
                                backStack.removeLastOrNull()
                            })
                        },
                        onBack = {
                            backStack.removeLastOrNull()
                        },
                        onViewFullDocument = {
                            backStack.add(Destinations.DocumentViewer(id = id))
                        }
                    )
            }
        }

        VaultSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun DocumentDetailContent(
    doc: VaultDocumentEntity,
    onUpdateName: (String, String, Long?) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    onViewFullDocument: () -> Unit
) {
    val isNote = doc.mimeType == "text/plain"
    val presetCategory = doc.category.isEmpty() || doc.category in SaveCategories
    var selectedCategory by remember(doc.category) {
        mutableStateOf(if (presetCategory) doc.category else OtherCategory)
    }
    var customCategory by remember(doc.category) {
        mutableStateOf(if (presetCategory) "" else doc.category)
    }
    val resolvedCategory =
        if (selectedCategory == OtherCategory) customCategory.trim() else selectedCategory.trim()
    var editableName by remember(doc.name) { mutableStateOf(doc.name) }
    var originalBody by remember(doc.relativePath, doc.sizeBytes) { mutableStateOf<String?>(null) }
    var editableBody by remember(doc.relativePath, doc.sizeBytes) { mutableStateOf("") }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nameChanged = editableName.isNotBlank() && editableName != doc.name
    val categoryChanged = resolvedCategory != doc.category
    val bodyChanged = originalBody != null && editableBody != originalBody
    val canSave = nameChanged || categoryChanged || (bodyChanged && editableBody.isNotBlank())
    val dirty = nameChanged || categoryChanged || bodyChanged

    BackHandler(enabled = dirty) {
        showDiscardDialog = true
    }

    LaunchedEffect(doc.relativePath, doc.sizeBytes, isNote) {
        if (!isNote) return@LaunchedEffect
        val text = withContext(Dispatchers.IO) { readTextDocument(context, doc.relativePath) }
        originalBody = text
        editableBody = text
    }

    val preview by produceState<Bitmap?>(
        initialValue = null,
        key1 = doc.relativePath,
        key2 = doc.mimeType
    ) {
        value = withContext(Dispatchers.IO) {
            loadDocumentPreview(context, doc)
        }
    }

    SetTopBar(
        title = doc.name,
        onBackClick = {
            if (dirty) {
                showDiscardDialog = true
            } else {
                onBack()
            }
        },
        actions = {
            IconButton(onClick = { showDeleteDialog = true }) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete Document",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            if (isNote) {
                OutlinedTextField(
                    value = editableBody,
                    onValueChange = { editableBody = it },
                    label = { Text("Note") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    enabled = originalBody != null,
                )
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .fillMaxWidth()
                        .height(280.dp)
                        .clickable { onViewFullDocument() },
                    contentAlignment = Alignment.Center
                ) {
                    if (preview != null) {
                        Image(
                            bitmap = preview!!.asImageBitmap(),
                            contentDescription = "Document Preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                            contentDescription = "Document Preview",
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            DocumentDetailRow("Name", editableName, enabled = true, onValueChange = {
                editableName = it
            })

            CategoryRow(
                category = selectedCategory,
                customCategory = customCategory,
                onCategoryChange = { selectedCategory = it },
                onCustomCategoryChange = { customCategory = it },
            )

            Spacer(Modifier.height(16.dp))

            DocumentDetailRow(
                "Type",
                doc.mimeType?.substringAfter("/")?.uppercase() ?: "UNKNOWN"
            )

            Spacer(Modifier.height(16.dp))

            DocumentDetailRow("Size", formatFileSize(doc.sizeBytes))

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    val body = editableBody
                    val size = if (bodyChanged) body.toByteArray().size.toLong() else null
                    scope.launch {
                        if (bodyChanged) {
                            withContext(Dispatchers.IO) {
                                overwriteTextDocument(context, doc.relativePath, body)
                            }
                        }
                        onUpdateName(editableName, resolvedCategory, size)
                    }
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            ) {
                Text(if (isNote || categoryChanged) "Save" else "Update Name")
            }
        }
    }

    if (showDiscardDialog) {
        VaultAlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = "Discard Changes?",
            text = "You have unsaved changes. Are you sure you want to go back?",
            confirmText = "Discard",
            onConfirm = {
                showDiscardDialog = false
                onBack()
            },
            onDismiss = { showDiscardDialog = false },
        )
    }

    if (showDeleteDialog) {
        DeleteConfirmationDialog(
            onConfirm = {
                showDeleteDialog = false
                onDelete()
            },
            onDismiss = {
                showDeleteDialog = false
            }
        )
    }
}

@Composable
fun DocumentDetailRow(
    title: String,
    value: String,
    onValueChange: (String) -> Unit = {},
    enabled: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(title) },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true
    )
}

@Composable
fun DeleteConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    VaultAlertDialog(
        onDismissRequest = onDismiss,
        title = "Delete Document",
        text = "Are you sure you want to delete this document? This action cannot be undone.",
        confirmText = "Delete",
        confirmColor = MaterialTheme.colorScheme.error,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
