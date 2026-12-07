package com.example.sample.storage.documentsListingScreen

import android.Manifest
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.sample.common.AppMessages
import com.example.sample.common.VaultAlertDialog
import com.example.sample.navigation.LocalBackStack
import com.example.sample.navigation.SetTopBar
import com.example.sample.storage.SelectedDocument
import com.example.sample.storage.getDocumentInfo
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel

@Composable
fun AddDocumentScreen(
    familyMemberId: String? = null,
    viewModel: StorageViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val backStack = LocalBackStack.current
    var selectedDocument by remember { mutableStateOf<SelectedDocument?>(null) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var editableName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }
    var customCategory by remember { mutableStateOf("") }
    var source by remember { mutableStateOf(VaultSource.Upload) }
    var noteBody by remember { mutableStateOf("") }
    var pendingScanUri by remember { mutableStateOf<Uri?>(null) }
    var showDiscard by remember { mutableStateOf(false) }

    val preview by produceState<Bitmap?>(null, selectedUri, selectedDocument?.mimeType) {
        value = withContext(Dispatchers.IO) {
            if (selectedUri != null && selectedDocument != null) {
                loadDocumentPreviewFromUri(context, selectedUri.toString(), selectedDocument!!.mimeType)
            } else {
                null
            }
        }
    }
    val canSave = when (source) {
        VaultSource.Note -> noteBody.isNotBlank()
        else -> selectedUri != null
    }
    val dirty = noteBody.isNotBlank() || selectedUri != null ||
        editableName.isNotBlank() || selectedCategory.isNotBlank() || customCategory.isNotBlank()

    fun leave() {
        backStack.removeLastOrNull()
    }

    fun requestLeave() {
        if (dirty) showDiscard = true else leave()
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingScanUri ?: return@rememberLauncherForActivityResult
        if (!saved) return@rememberLauncherForActivityResult
        val name = "Photo_${System.currentTimeMillis()}.jpg"
        val length = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
        }.getOrNull() ?: 0L
        selectedUri = uri
        selectedDocument = SelectedDocument(uri.toString(), length, name, "image/jpeg")
        editableName = name
        source = VaultSource.Scan
    }

    fun launchPhoto() {
        val scans = File(context.cacheDir, "scans").apply { mkdirs() }
        val file = File(scans, "scan_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingScanUri = uri
        takePicture.launch(uri)
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchPhoto()
        else AppMessages.show("Camera permission needed to take a photo")
    }

    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val docInfo = getDocumentInfo(context, uri)
        selectedDocument = docInfo
        selectedUri = uri
        editableName = docInfo.fileName
        source = VaultSource.Upload
    }

    BackHandler { requestLeave() }
    SetTopBar(title = "Add Document", onBackClick = { requestLeave() })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        Text(
            if (familyMemberId == null) "Add a file or a note to your vault."
            else "This file is saved on this family member.",
            color = Muted,
            fontSize = 14.sp,
        )
        Spacer(Modifier.height(16.dp))
        SourceRow(
            source,
            onScan = { cameraPermission.launch(Manifest.permission.CAMERA) },
            onPickFile = { documentPicker.launch(arrayOf("*/*")) },
            onSelectNote = {
                source = VaultSource.Note
                selectedUri = null
                selectedDocument = null
                if (editableName.isBlank()) editableName = "Secure Note"
            },
        )
        Spacer(Modifier.height(14.dp))
        SheetBody(
            source, noteBody, { noteBody = it }, preview,
            fileName = editableName,
            onScan = { cameraPermission.launch(Manifest.permission.CAMERA) },
            onPickFile = { documentPicker.launch(arrayOf("*/*")) },
        )
        TitleField(editableName) { editableName = it }
        CategoryRow(selectedCategory, customCategory, { selectedCategory = it }, { customCategory = it })
        if (source != VaultSource.Note) {
            Spacer(Modifier.height(16.dp))
            Text(
                "Vault keeps its own encrypted copy. The original file stays where it is, so this uses extra storage.",
                color = Color(0xFF8A5A00),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFFFF4E0))
                    .padding(12.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        SaveButton(canSave) {
            val category = if (selectedCategory == OtherCategory) customCategory.trim() else selectedCategory.trim()
            val saved = saveCurrentDocument(
                viewModel, context, source, noteBody, editableName, category,
                selectedUri, selectedDocument, familyMemberId,
            )
            if (saved) {
                AppMessages.show("Document saved")
                leave()
            }
        }
        TextButton(onClick = { requestLeave() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Cancel", color = Muted)
        }
    }

    if (showDiscard) {
        VaultAlertDialog(
            onDismissRequest = { showDiscard = false },
            title = "Discard document?",
            text = "This document will not be saved.",
            confirmText = "Discard",
            onConfirm = { showDiscard = false; leave() },
            dismissText = "Keep editing",
            onDismiss = { showDiscard = false },
        )
    }
}

@Composable
private fun SourceRow(
    source: VaultSource,
    onScan: () -> Unit,
    onPickFile: () -> Unit,
    onSelectNote: () -> Unit,
) {
    Text("SELECT SOURCE", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        SourceTile("Take photo", "Camera", Icons.Default.CameraAlt, source == VaultSource.Scan, Modifier.weight(1f), onScan)
        SourceTile("Upload File", "PDF, JPG, PNG", Icons.Default.CloudUpload, source == VaultSource.Upload, Modifier.weight(1f), onPickFile)
        SourceTile("Secure Note", "Plain Text", Icons.Default.Description, source == VaultSource.Note, Modifier.weight(1f), onSelectNote)
    }
}

