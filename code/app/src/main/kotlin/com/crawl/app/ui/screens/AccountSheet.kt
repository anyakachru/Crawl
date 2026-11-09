package com.crawl.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

// Created the back bone of the file for me to fill in inculding hearder comments, comments, and
//functions. Was used to debug some probelms. Used google gemeni

/**
 * Account page that pops up from Profile > Settings > Account.
 * UI only for now: there is no backend, so nothing is kept after the app closes
 * and Log Out just closes the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSheet(
    displayName: String,
    username: String,
    email: String,
    avatarUri: String?,
    onSave: (displayName: String, username: String, email: String, avatarUri: String?) -> Unit,
    onLogOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    var nameInput by rememberSaveable { mutableStateOf(displayName) }
    var usernameInput by rememberSaveable { mutableStateOf(username) }
    var emailInput by rememberSaveable { mutableStateOf(email) }
    var avatarInput by rememberSaveable { mutableStateOf(avatarUri) }

    // The system photo picker needs no storage permission
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) avatarInput = uri.toString()
    }

    val canSave = nameInput.isNotBlank() && usernameInput.isNotBlank() && emailInput.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Account",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(18.dp))

            ProfileAvatar(imageUri = avatarInput, size = 72.dp)

            TextButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            ) {
                Text("Update Profile Picture")
            }

            Spacer(modifier = Modifier.height(8.dp))

            AccountField(label = "Name", value = nameInput, onValueChange = { nameInput = it })
            AccountField(label = "Username", value = usernameInput, onValueChange = { usernameInput = it })
            AccountField(
                label = "Email",
                value = emailInput,
                onValueChange = { emailInput = it },
                keyboardType = KeyboardType.Email,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { onSave(nameInput.trim(), usernameInput.trim(), emailInput.trim(), avatarInput) },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save Changes")
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onLogOut,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Log Out")
            }
        }
    }
}

/** The user's chosen photo, or the default person icon if they haven't picked one. */
@Composable
fun ProfileAvatar(
    imageUri: String?,
    size: Dp,
) {
    Surface(
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (imageUri == null) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Profile picture",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(size / 2),
                )
            } else {
                AsyncImage(
                    model = imageUri,
                    contentDescription = "Profile picture",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            }
        }
    }
}

@Composable
private fun AccountField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
    )
}
