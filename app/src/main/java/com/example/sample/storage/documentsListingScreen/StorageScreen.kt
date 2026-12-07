package com.example.sample.storage.documentsListingScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import com.example.sample.common.VaultSnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sample.common.ErrorState
import com.example.sample.common.VaultAlertDialog
import com.example.sample.common.LoadingState
import com.example.sample.navigation.Destinations
import com.example.sample.navigation.LocalBackStack
import com.example.sample.storage.data.VaultDocumentEntity
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun StorageScreen(viewModel: StorageViewModel = koinViewModel()) {
    val scope = rememberCoroutineScope()
    val backStack = LocalBackStack.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All Files") }
    var sortAz by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<VaultDocumentEntity?>(null) }

    LaunchedEffect(searchQuery) { viewModel.getDocuments(searchQuery) }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when (val state = uiState) {
            is StorageUiState.Loading -> LoadingState(title = "Loading Documents...")
            is StorageUiState.Error -> ErrorState(
                title = "Error Loading Documents",
                description = state.message,
                image = Icons.Default.Storage,
                onRetry = { viewModel.getDocuments(searchQuery) },
            )

            is StorageUiState.Success -> StorageDocumentList(
                documents = state.documents,
                allDocuments = state.allDocuments,
                searchQuery = searchQuery,
                categoryFilter = categoryFilter,
                sortAz = sortAz,
                onCategoryFilter = { categoryFilter = it },
                onSearchChange = { searchQuery = it; viewModel.getDocuments(it) },
                onClearSearch = { searchQuery = ""; viewModel.getDocuments() },
                onToggleSort = { sortAz = !sortAz },
                onOpen = { backStack.add(Destinations.DocumentViewer(id = it)) },
                onEdit = { backStack.add(Destinations.DocumentDetailScreen(id = it)) },
                onDelete = { pendingDelete = it },
            )
        }

        FloatingActionButton(
            onClick = { backStack.add(Destinations.AddDocument()) },
            containerColor = Navy,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add document")
        }
        VaultSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    pendingDelete?.let { doc ->
        VaultAlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = Icons.Default.Delete,
            iconTint = Heart,
            title = "Delete document?",
            text = "\"${doc.name}\" will be removed from this device.",
            confirmText = "Delete",
            confirmColor = Heart,
            onConfirm = {
                viewModel.deleteDocument(doc.id)
                pendingDelete = null
                scope.launch { snackbarHostState.showSnackbar("Document deleted") }
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
