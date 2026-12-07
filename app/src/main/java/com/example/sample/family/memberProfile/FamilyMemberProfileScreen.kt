package com.example.sample.family.memberProfile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material3.FloatingActionButton
import com.example.sample.common.AppMessages
import com.example.sample.common.EmptyState
import com.example.sample.common.VaultAlertDialog
import com.example.sample.common.ErrorState
import com.example.sample.common.LoadingState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import com.example.sample.common.VaultSnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.sample.navigation.SetTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sample.family.MemberInfoCard
import com.example.sample.navigation.Destinations
import com.example.sample.navigation.LocalBackStack
import com.example.sample.storage.StorageDocumentCard
import com.example.sample.storage.data.VaultDocumentEntity
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

private val Navy = Color(0xFF1B2559)
private val Page = Color(0xFFF4F6FB)
private val Heart = Color(0xFFE11D48)

@Composable
fun FamilyMemberProfileScreen(
    memberId: String,
    viewModel: FamilyMemberProfileViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val backStack = LocalBackStack.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingDeleteDocId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(memberId) {
        viewModel.loadMember(memberId)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is MemberProfileEvent.DeletedSuccessfully -> {
                    AppMessages.show("Member deleted")
                    backStack.removeLastOrNull()
                }
                is MemberProfileEvent.DocumentSaved -> snackbarHostState.showSnackbar("Document saved")
                is MemberProfileEvent.DocumentDeleted -> snackbarHostState.showSnackbar("Document deleted")
                is MemberProfileEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    SetTopBar(
        title = uiState.member?.name ?: "Member Profile"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when {
            uiState.isLoading -> {
                LoadingState(title = "Loading Member Profile...")
            }

            uiState.error != null -> {
                ErrorState(
                    title = "Error Loading Profile",
                    description = uiState.error ?: "Member profile could not be loaded",
                    image = Icons.Default.FamilyRestroom
                )
            }

            uiState.member != null -> {
                MemberProfileContent(
                    uiState = uiState,
                    onDocumentClick = { docId ->
                        backStack.add(Destinations.DocumentViewer(id = docId))
                    },
                    onEditDocument = { docId ->
                        backStack.add(Destinations.DocumentDetailScreen(id = docId))
                    },
                    onDeleteDocument = { id -> pendingDeleteDocId = id },
                )
            }
        }

        FloatingActionButton(
            onClick = { backStack.add(Destinations.AddDocument(familyMemberId = memberId)) },
            containerColor = Navy,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add document")
        }

        VaultSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    // ── Delete document confirmation ──────────────────────────────────────────

    pendingDeleteDocId?.let { id ->
        VaultAlertDialog(
            onDismissRequest = { pendingDeleteDocId = null },
            icon = Icons.Default.Delete,
            iconTint = Heart,
            title = "Delete Document?",
            text = "This action cannot be undone.",
            confirmText = "Delete",
            confirmColor = Heart,
            onConfirm = {
                viewModel.deleteDocument(id)
                pendingDeleteDocId = null
            },
            onDismiss = { pendingDeleteDocId = null },
        )
    }
}

// ── Profile content ───────────────────────────────────────────────────────────

@Composable
private fun MemberProfileContent(
    uiState: MemberProfileUiState,
    onDocumentClick: (String) -> Unit,
    onEditDocument: (String) -> Unit,
    onDeleteDocument: (String) -> Unit,
) {
    val member = uiState.member ?: return

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── Member info header card ───────────────────────────────────────────
        item(key = "member_info") {
            MemberInfoCard(member = member)
        }

        // ── Documents section header ──────────────────────────────────────────
        item(key = "docs_header") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Text("Documents", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Navy)
                Spacer(Modifier.size(8.dp))
                Text(
                    "${uiState.documents.size}",
                    color = Color(0xFF3D5AFE),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFE8EEFF))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }

        if (uiState.documents.isEmpty()) {
            item(key = "docs_empty") {
                EmptyState(
                    title = "No documents yet",
                    description = "Tap + to add a document for ${member.name}",
                    image = Icons.AutoMirrored.Filled.InsertDriveFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                )
            }
        } else {
            items(uiState.documents, key = { it.id }) { doc ->
                StorageDocumentCard(
                    document = doc,
                    onClick = { onDocumentClick(doc.id) },
                    onEditClick = { onEditDocument(doc.id) },
                    onDeleteClick = { onDeleteDocument(doc.id) },
                )
            }
        }

        // Bottom spacer so FAB doesn't overlap last item
        item(key = "spacer_bottom") { Spacer(Modifier.height(80.dp)) }
    }
}
