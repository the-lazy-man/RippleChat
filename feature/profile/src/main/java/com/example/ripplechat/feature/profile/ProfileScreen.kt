package com.example.ripplechat.feature.profile
import com.example.ripplechat.core.common.navigation.Destination

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.example.ripplechat.core.ui.components.FullScreenImageViewer
import com.example.ripplechat.core.ui.payment.UpiPayment
import com.google.firebase.auth.FirebaseAuth
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    navController: NavController,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val ctx = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val userState by viewModel.user.collectAsState()
    var name by remember(userState.uid, userState.name) { mutableStateOf(userState.name) }
    var upiId by remember(userState.uid, userState.upiId) { mutableStateOf(userState.upiId ?: "") }

    var showPreview by remember { mutableStateOf(false) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var brightness by remember { mutableFloatStateOf(0f) } // -1..+1
    var showAvatar by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var scannedUser by remember { mutableStateOf<JSONObject?>(null) }

    val brightnessMatrix = remember(brightness) {
        ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, 255f * brightness,
                0f, 1f, 0f, 0f, 255f * brightness,
                0f, 0f, 1f, 0f, 255f * brightness,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pickedUri = uri
            showPreview = true
        }
    }

    // QR scanner (shares the "Scan" pager page). Locked to portrait for a consistent preview.
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (contents != null) {
            try {
                val json = JSONObject(contents)
                if (json.has("uid") && json.has("name")) scannedUser = json
                else scope.launch { snackbarHostState.showSnackbar("Invalid QR Code") }
            } catch (e: Exception) {
                scope.launch { snackbarHostState.showSnackbar("Invalid QR Code format") }
            }
        }
    }
    val launchScanner = {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("Scan RippleChat QR Code")
            setCameraId(0)
            setBeepEnabled(false)
            setBarcodeImageEnabled(false)
            setOrientationLocked(true)
        }
        scanLauncher.launch(options)
    }

    // Generate the user's QR off the main thread so it never blocks composition
    // (this page is pre-composed by the dashboard pager).
    val hasUpi = upiId.isNotBlank()
    val qrContent = """{"uid":"${userState.uid}","name":"${userState.name}","vpa":"$upiId"}"""
    val qrBitmap by produceState<Bitmap?>(initialValue = null, qrContent, hasUpi) {
        value = if (hasUpi) withContext(Dispatchers.Default) { generateQrCode(qrContent) } else null
    }

    LaunchedEffect(viewModel.updateState) {
        when (val s = viewModel.updateState) {
            is ProfileState.Success -> scope.launch { snackbarHostState.showSnackbar("Updated") }
            is ProfileState.Error -> scope.launch { snackbarHostState.showSnackbar(s.message) }
            else -> {}
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // --- Header: avatar with camera edit badge, name, email ---
            Box(contentAlignment = Alignment.BottomEnd) {
                AsyncImage(
                    model = userState.profileImageUrl
                        ?: "https://ui-avatars.com/api/?name=${Uri.encode(userState.name)}",
                    contentDescription = "Profile picture",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(enabled = userState.profileImageUrl != null) { showAvatar = true }
                )
                FilledTonalIconButton(
                    onClick = { launcher.launch("image/*") },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = "Change photo", modifier = Modifier.size(18.dp))
                }
            }
            Text(userState.name, style = MaterialTheme.typography.titleLarge)
            Text(
                userState.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // --- Editable fields ---
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = upiId,
                onValueChange = { upiId = it },
                label = { Text("UPI ID (VPA) for receiving payments") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // --- Icon action row (Paytm / GPay style) ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ProfileAction(Icons.Default.Save, "Save") {
                    viewModel.updateName(name)
                    viewModel.updateUpiId(upiId)
                    scope.launch { snackbarHostState.showSnackbar("Profile saved") }
                }
                ProfileAction(Icons.Default.Share, "Share") {
                    val shareLink = "ripplechat://chat/${userState.uid}/${userState.name}"
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, "Chat with me on RippleChat! Click here: $shareLink")
                        type = "text/plain"
                    }
                    ctx.startActivity(Intent.createChooser(sendIntent, "Share your profile link"))
                }
                ProfileAction(Icons.AutoMirrored.Filled.Logout, "Logout", tint = MaterialTheme.colorScheme.error) {
                    showLogoutConfirm = true
                }
            }

            // --- QR pager: My QR  ⇄  Scan ---
            val qrPager = rememberPagerState(pageCount = { 2 })
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                HorizontalPager(
                    state = qrPager,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                ) { page ->
                    if (page == 0) {
                        MyQrPage(qrBitmap = qrBitmap, hasUpi = hasUpi, name = userState.name, upi = upiId)
                    } else {
                        ScanQrPage(onScan = launchScanner)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    repeat(2) { i ->
                        val selected = qrPager.currentPage == i
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (selected) 9.dp else 7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                )
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        // --- Photo preview & brightness adjust (existing) ---
        if (showPreview && pickedUri != null) {
            AlertDialog(
                onDismissRequest = { showPreview = false },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.uploadProcessedPicture(ctx.contentResolver, pickedUri!!, brightness)
                        showPreview = false
                    }) { Text("Upload") }
                },
                dismissButton = {
                    TextButton(onClick = { showPreview = false }) { Text("Cancel") }
                },
                title = { Text("Preview & Adjust") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AsyncImage(
                            model = pickedUri,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(MaterialTheme.shapes.medium),
                            colorFilter = ColorFilter.colorMatrix(brightnessMatrix)
                        )
                        Text("Brightness")
                        Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -1f..1f)
                    }
                }
            )
        }

        // --- Logout confirm ---
        if (showLogoutConfirm) {
            AlertDialog(
                onDismissRequest = { showLogoutConfirm = false },
                title = { Text("Log out?") },
                text = { Text("You'll need to sign in again to use RippleChat.") },
                confirmButton = {
                    TextButton(onClick = {
                        showLogoutConfirm = false
                        viewModel.logout {
                            navController.navigate(Destination.Login.route) {
                                popUpTo(Destination.Dashboard.route) { inclusive = true }
                            }
                        }
                    }) { Text("Log out", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") } }
            )
        }

        // --- Scanned-user dialog (Chat / Pay) ---
        scannedUser?.let { json ->
            val sUid = json.optString("uid")
            val sName = json.optString("name")
            val sVpa = json.optString("vpa")
            AlertDialog(
                onDismissRequest = { scannedUser = null },
                title = { Text(sName.ifBlank { "RippleChat user" }) },
                text = { Text(if (sVpa.isNotBlank()) "UPI: $sVpa" else "Start a chat with this user.") },
                confirmButton = {
                    TextButton(onClick = {
                        val myUid = FirebaseAuth.getInstance().currentUser?.uid
                        scannedUser = null
                        if (myUid != null && sUid.isNotBlank()) {
                            val chatId = if (myUid < sUid) "$myUid-$sUid" else "$sUid-$myUid"
                            navController.navigate(Destination.Chat.create(chatId, sUid, sName))
                        }
                    }) { Text("Chat") }
                },
                dismissButton = {
                    if (sVpa.isNotBlank()) {
                        TextButton(onClick = {
                            scannedUser = null
                            val launched = UpiPayment.launch(
                                context = ctx,
                                payeeVpa = sVpa,
                                payeeName = sName,
                                note = "Payment via RippleChat"
                            )
                            if (!launched) {
                                scope.launch { snackbarHostState.showSnackbar("No UPI app found") }
                            }
                        }) { Text("Pay") }
                    }
                }
            )
        }

        // --- Full-screen avatar viewer ---
        if (showAvatar && userState.profileImageUrl != null) {
            Dialog(
                onDismissRequest = { showAvatar = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                FullScreenImageViewer(imageUrl = userState.profileImageUrl!!, onDismiss = { showAvatar = false })
            }
        }
    }
}

/** A circular icon button with a label below — the Paytm/GPay-style profile action. */
@Composable
private fun ProfileAction(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.size(52.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(contentColor = tint)
        ) {
            Icon(icon, contentDescription = label)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

/** "My QR" pager page — the user's generated UPI/contact QR. */
@Composable
private fun MyQrPage(qrBitmap: Bitmap?, hasUpi: Boolean, name: String, upi: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("My QR code", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        when {
            !hasUpi -> Text(
                "Add your UPI ID above and tap Save to generate your QR.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            qrBitmap != null -> Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "My QR code",
                modifier = Modifier.size(190.dp)
            )
            else -> CircularProgressIndicator()
        }
        Spacer(Modifier.height(10.dp))
        Text(name, style = MaterialTheme.typography.titleMedium)
        if (hasUpi) {
            Text(upi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Scan" pager page — tap to launch the QR scanner. */
@Composable
private fun ScanQrPage(onScan: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onScan)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.QrCodeScanner,
            contentDescription = "Scan a QR code",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text("Scan a QR code", style = MaterialTheme.typography.titleSmall)
        Text(
            "Tap to scan a friend's RippleChat code to chat or pay.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

fun generateQrCode(content: String): Bitmap? {
    return try {
        val writer = QRCodeWriter()
        val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, 512, 512)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
        bitmap
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
