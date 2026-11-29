package com.example.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.Product
import com.example.domain.model.ProductCategories
import com.example.ui.components.AnimatedSuccessIcon
import com.example.ui.components.PopIn
import com.example.ui.components.ProductImage
import com.example.ui.components.ServerErrorBanner
import com.example.ui.components.ObserveEvents
import com.example.ui.viewmodel.AppViewModelProvider
import com.example.domain.validation.ProductValidator
import com.example.ui.components.ValidatedTextField
import com.example.ui.permissions.hasPermission
import com.example.ui.permissions.openAppSettings
import com.example.ui.viewmodel.PublishFormState
import com.example.ui.viewmodel.WorkshopEvent
import com.example.ui.viewmodel.WorkshopViewModel
import com.example.ui.theme.NegroCarbon
import com.example.ui.theme.TurquesaClaro
import com.example.ui.theme.TurquesaOscuro
import com.example.ui.theme.TurquesaTextil

@Composable
fun WorkshopProfileScreen(
    onNewProductPublished: (Product) -> Unit,
    onProductDeleted: (Product) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkshopViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val myProducts by viewModel.myProducts.collectAsStateWithLifecycle()
    val partner by viewModel.currentPartner.collectAsStateWithLifecycle()

    // Métricas de impacto
    val totalKgSaved = myProducts.sumOf { it.kgSaved }
    val totalLitersSaved = myProducts.sumOf { it.litersWater }

    // rememberSaveable: el diálogo y el aviso siguen abiertos al rotar (el formulario vive en el ViewModel)
    var showPublishDialog by rememberSaveable { mutableStateOf(false) }

    var productToDelete by remember { mutableStateOf<Product?>(null) }

    var publishSuccessMsg by rememberSaveable { mutableStateOf<String?>(null) }

    // Resultados de publicar / eliminar / cerrar sesión (llegan aunque el teléfono haya rotado)
    ObserveEvents(viewModel.events) { event ->
        when (event) {
            is WorkshopEvent.Saved -> {
                showPublishDialog = false
                if (event.isNew) {
                    onNewProductPublished(event.product)
                    publishSuccessMsg = "¡Prenda '${event.product.title}' publicada exitosamente en el catálogo!"
                } else {
                    publishSuccessMsg = "Los cambios de '${event.product.title}' se guardaron en el catálogo."
                }
            }
            is WorkshopEvent.Deleted -> onProductDeleted(event.product)
            WorkshopEvent.LoggedOut -> onLogout()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF9F9F8)),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        viewModel.actionError?.let { error ->
            item {
                ServerErrorBanner(
                    message = error,
                    onRetry = {
                        viewModel.dismissActionError()
                        viewModel.refresh()
                    },
                    onDismiss = viewModel::dismissActionError
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(TurquesaTextil),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(partner?.initials.orEmpty(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    partner?.name.orEmpty(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = NegroCarbon
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    Icons.Default.Verified,
                                    contentDescription = "Socia Verificada",
                                    tint = TurquesaTextil,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                "${partner?.workshopName.orEmpty()} · ${partner?.comuna.orEmpty()}",
                                fontSize = 13.sp,
                                color = TurquesaOscuro,
                                fontWeight = FontWeight.Medium
                            )
                            Surface(
                                color = TurquesaClaro,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(
                                    partner?.memberCode?.let { "Socia Acreditada #$it" } ?: "Socia Acreditada",
                                    fontSize = 11.sp,
                                    color = TurquesaOscuro,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = Color(0xFFF0F0EE))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Email, contentDescription = null, tint = TurquesaOscuro, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(partner?.email.orEmpty(), fontSize = 12.sp, color = NegroCarbon.copy(alpha = 0.8f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = TurquesaOscuro, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(partner?.phone.orEmpty(), fontSize = 12.sp, color = NegroCarbon.copy(alpha = 0.8f))
                    }

                    OutlinedButton(
                        onClick = viewModel::logout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cerrar sesión")
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Impacto Ambiental de tu Taller",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = NegroCarbon
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ImpactStatCard(
                        emoji = "⚖️",
                        value = "%.1f kg".format(totalKgSaved),
                        label = "Tela Rescatada",
                        modifier = Modifier.weight(1f)
                    )
                    ImpactStatCard(
                        emoji = "🧥",
                        value = "${myProducts.size}",
                        label = "Prendas Publicadas",
                        modifier = Modifier.weight(1f)
                    )
                    ImpactStatCard(
                        emoji = "💧",
                        value = if (totalLitersSaved >= 1000) "${totalLitersSaved / 1000}k L" else "$totalLitersSaved L",
                        label = "Agua Ahorrada",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    viewModel.resetPublishForm()
                    showPublishDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = TurquesaTextil),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Default.AddCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Publicar Nueva Prenda en el Catálogo", fontWeight = FontWeight.Bold)
            }
        }

        item {
            Text(
                "Tus Prendas en Catálogo (${myProducts.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = NegroCarbon
            )
        }

        items(myProducts, key = { it.id }) { prod ->
            Card(
                modifier = Modifier
                    .animateItem()
                    .fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    prod.imagePath?.let { path ->
                        ProductImage(
                            imagePath = path,
                            contentDescription = prod.title,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(prod.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Categoría: ${prod.category} · ${prod.ecoTag}", fontSize = 11.sp, color = NegroCarbon.copy(alpha = 0.6f))
                        Text(
                            "$${"%,d".format(prod.price).replace(',', '.')}",
                            color = TurquesaOscuro,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    if (viewModel.deletingProductId == prod.id) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = TurquesaTextil)
                    } else {
                        Row {
                            IconButton(onClick = {
                                viewModel.startEdit(prod)
                                showPublishDialog = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Editar ${prod.title}", tint = TurquesaOscuro)
                            }
                            IconButton(onClick = { productToDelete = prod }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Eliminar ${prod.title}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPublishDialog) {
        PublishProductDialog(
            form = viewModel.publishForm,
            onTitleChange = viewModel::onTitleChange,
            onPriceChange = viewModel::onPriceChange,
            onCategoryChange = viewModel::onCategoryChange,
            onEcoTagChange = viewModel::onEcoTagChange,
            onDescriptionChange = viewModel::onDescriptionChange,
            onCreateCameraUri = viewModel::createCameraUri,
            onPhotoUriSelected = viewModel::onPhotoUriSelected,
            onPhotoRemoved = viewModel::onPhotoRemoved,
            onPhotoError = viewModel::onPhotoError,
            onDismiss = { showPublishDialog = false },
            onSubmit = viewModel::submitPublishForm
        )
    }

    productToDelete?.let { prod ->
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Eliminar prenda", fontWeight = FontWeight.Bold) },
            text = { Text("¿Quieres quitar '${prod.title}' del catálogo? Esta acción no se puede deshacer.") },
            confirmButton = {
                Button(
                    onClick = {
                        productToDelete = null
                        viewModel.deleteProduct(prod)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                OutlinedButton(onClick = { productToDelete = null }) { Text("Cancelar") }
            }
        )
    }

    publishSuccessMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { publishSuccessMsg = null },
            icon = { AnimatedSuccessIcon(tint = TurquesaTextil) },
            title = { Text("Catálogo actualizado", fontWeight = FontWeight.Bold) },
            text = { Text(msg) },
            confirmButton = {
                Button(onClick = { publishSuccessMsg = null }, colors = ButtonDefaults.buttonColors(containerColor = TurquesaTextil)) {
                    Text("Aceptar")
                }
            }
        )
    }
}

@Composable
fun ImpactStatCard(
    emoji: String,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(emoji, fontSize = 20.sp)
            Text(
                value,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                color = TurquesaOscuro,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                label,
                fontSize = 10.sp,
                color = NegroCarbon.copy(alpha = 0.7f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

/** Formulario de publicación; la validación está en WorkshopViewModel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublishProductDialog(
    form: PublishFormState,
    onTitleChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onEcoTagChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onCreateCameraUri: () -> Uri,
    onPhotoUriSelected: (Uri) -> Unit,
    onPhotoRemoved: () -> Unit,
    onPhotoError: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val context = LocalContext.current

    // Sobrevive si se recrea la pantalla
    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var cameraPermissionDenied by rememberSaveable { mutableStateOf(false) }

    // Cámara (TakePicture + FileProvider)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val uri = pendingCameraUri
        if (success && uri != null) onPhotoUriSelected(uri)
        pendingCameraUri = null
    }

    val launchCamera = {
        val uri = onCreateCameraUri()
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    // Selector de fotos (sin permiso de almacenamiento)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) onPhotoUriSelected(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        cameraPermissionDenied = !isGranted
        if (isGranted) {
            launchCamera()
        } else {
            onPhotoError("Se necesita permiso de cámara para tomar fotos. También puedes elegir una de la galería.")
        }
    }

    AlertDialog(
        onDismissRequest = { if (!form.isSubmitting) onDismiss() },
        title = {
            Text(
                if (form.isEditing) "Editar Prenda" else "Publicar Prenda como Socia",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                form.generalError?.let { error ->
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            error,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                // Foto
                Text("Fotografía de la Prenda *", fontSize = 12.sp, fontWeight = FontWeight.Bold)

                val photo = form.photo
                val currentPhotoPath = form.editingProduct?.imagePath
                if (photo == null && currentPhotoPath != null) {
                    // Al editar se muestra la foto actual; los botones de abajo la reemplazan
                    ProductImage(
                        imagePath = currentPhotoPath,
                        contentDescription = "Foto actual",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Text("Foto actual. Puedes reemplazarla:", fontSize = 11.sp, color = NegroCarbon.copy(alpha = 0.7f))
                }
                if (photo != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.LightGray),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        Image(
                            bitmap = photo.asImageBitmap(),
                            contentDescription = "Foto de la prenda",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        IconButton(
                            onClick = onPhotoRemoved,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(28.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Eliminar foto",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (hasPermission(context, Manifest.permission.CAMERA)) {
                                    launchCamera()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = !form.isLoadingPhoto,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = TurquesaTextil),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Cámara", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tomar Foto", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !form.isLoadingPhoto,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Galería", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galería", fontSize = 12.sp)
                        }
                    }
                }
                if (form.isLoadingPhoto) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = TurquesaTextil)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Procesando foto...", fontSize = 11.sp)
                    }
                }
                form.photoError?.let { PopIn { FieldErrorText(it) } }
                if (cameraPermissionDenied && form.photo == null) {
                    TextButton(onClick = { openAppSettings(context) }) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Activar cámara en Ajustes", fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Campos
                ValidatedTextField(
                    field = form.title,
                    onValueChange = onTitleChange,
                    label = "Nombre de la Prenda *",
                    placeholder = "Ej: Chaqueta Bomber Mezclilla",
                    leadingIcon = Icons.Default.Checkroom,
                    maxLength = ProductValidator.TITLE_MAX
                )

                ValidatedTextField(
                    field = form.price,
                    onValueChange = onPriceChange,
                    label = "Precio (CLP) *",
                    placeholder = "35000",
                    leadingIcon = Icons.Default.AttachMoney,
                    helperText = "Entre $1.000 y $2.000.000",
                    keyboardType = KeyboardType.Number
                )

                // Categoría
                Text("Categoría *", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProductCategories.values.forEach { cat ->
                        FilterChip(
                            selected = form.category == cat,
                            onClick = { onCategoryChange(cat) },
                            label = { Text(cat, fontSize = 11.sp) },
                            leadingIcon = if (form.category == cat) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null
                        )
                    }
                }
                form.categoryError?.let { PopIn { FieldErrorText(it) } }

                ValidatedTextField(
                    field = form.ecoTag,
                    onValueChange = onEcoTagChange,
                    label = "Material Textil Rescatado *",
                    leadingIcon = Icons.Default.Recycling,
                    maxLength = ProductValidator.ECO_TAG_MAX
                )

                ValidatedTextField(
                    field = form.description,
                    onValueChange = onDescriptionChange,
                    label = "Detalle de la Confección",
                    placeholder = "Describe la procedencia de la tela y detalles únicos...",
                    leadingIcon = Icons.Default.Description,
                    helperText = "Opcional",
                    maxLength = ProductValidator.DESCRIPTION_MAX,
                    singleLine = false,
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !form.isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = TurquesaTextil)
            ) {
                if (form.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (form.isEditing) "Guardando..." else "Publicando...")
                } else {
                    Text(if (form.isEditing) "Guardar cambios" else "Publicar")
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !form.isSubmitting) {
                Text("Cancelar")
            }
        }
    )
}

/** Error para campos no textuales. */
@Composable
private fun FieldErrorText(message: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Default.Error,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            fontSize = 11.sp
        )
    }
}
