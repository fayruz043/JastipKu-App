package com.jastipresu.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.domain.model.UserAddress
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextPrimaryLight
import com.jastipresu.ui.theme.LiquidTextSecondary
import com.jastipresu.ui.theme.LiquidTextSecondaryLight
import com.jastipresu.ui.theme.ProvideJastipKuLocale

@Composable
fun UserAddressDialog(
    initialAddress: UserAddress? = null,
    onDismiss: () -> Unit,
    onSave: (UserAddress) -> Unit,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight

    val defaultLabel = remember(context) {
        AppLocaleManager.getString(R.string.address_quick_chip_home, "Rumah")
    }
    var label by remember { mutableStateOf(initialAddress?.label ?: defaultLabel) }
    var recipientName by remember { mutableStateOf(initialAddress?.recipientName ?: "") }
    var phoneNumber by remember { mutableStateOf(initialAddress?.phoneNumber ?: "") }
    var fullAddress by remember { mutableStateOf(initialAddress?.fullAddress ?: "") }
    var landmark by remember { mutableStateOf(initialAddress?.landmark ?: "") }
    var latitude by remember { mutableStateOf(initialAddress?.latitude?.toString() ?: "") }
    var longitude by remember { mutableStateOf(initialAddress?.longitude?.toString() ?: "") }
    var isPrimary by remember { mutableStateOf(initialAddress?.isPrimary ?: false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        ProvideJastipKuLocale {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (initialAddress == null) R.string.address_dialog_add_title
                            else R.string.address_dialog_edit_title
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
                        color = textPrimary
                    )

                    // Label Alamat
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.address_dialog_label_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = textSecondary
                        )
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Nama Penerima
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.address_dialog_recipient_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = textSecondary
                        )
                        OutlinedTextField(
                            value = recipientName,
                            onValueChange = { recipientName = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Nomor Telepon
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.address_dialog_phone_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = textSecondary
                        )
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Alamat Lengkap
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.address_dialog_full_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = textSecondary
                        )
                        OutlinedTextField(
                            value = fullAddress,
                            onValueChange = { fullAddress = it },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                    }

                    // Patokan / Landmark
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.address_dialog_landmark_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = textSecondary
                        )
                        OutlinedTextField(
                            value = landmark,
                            onValueChange = { landmark = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // GPS Coordinates row
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latitude,
                            onValueChange = { latitude = it },
                            label = { Text(stringResource(R.string.address_dialog_lat_label)) },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = longitude,
                            onValueChange = { longitude = it },
                            label = { Text(stringResource(R.string.address_dialog_lng_label)) },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                latitude = "-6.3156"
                                longitude = "107.1706"
                            }
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.address_dialog_presuniv_btn), fontSize = 12.sp)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isPrimary,
                                onCheckedChange = { isPrimary = it }
                            )
                            Text(
                                stringResource(R.string.address_dialog_primary_check),
                                fontSize = 12.sp,
                                color = textPrimary
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Text(text = errorMessage!!, color = Color.Red, fontSize = 12.sp)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(stringResource(R.string.common_cancel))
                        }
                        GlassButton(
                            text = stringResource(R.string.address_save_btn),
                            onClick = {
                                if (label.isBlank() || recipientName.isBlank() || phoneNumber.isBlank() || fullAddress.isBlank()) {
                                    errorMessage = AppLocaleManager.getString(
                                        R.string.address_dialog_validation_required,
                                        "Semua field wajib diisi (kecuali patokan)."
                                    )
                                    return@GlassButton
                                }
                                val lat = latitude.trim().toDoubleOrNull()
                                val lng = longitude.trim().toDoubleOrNull()
                                val updated = UserAddress(
                                    id = initialAddress?.id ?: "",
                                    userId = initialAddress?.userId ?: "",
                                    label = label.trim(),
                                    recipientName = recipientName.trim(),
                                    phoneNumber = phoneNumber.trim(),
                                    fullAddress = fullAddress.trim(),
                                    landmark = landmark.trim(),
                                    latitude = lat,
                                    longitude = lng,
                                    isPrimary = isPrimary
                                )
                                onSave(updated)
                            },
                            variant = GlassButtonVariant.PRIMARY,
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }
            }
        }
    }
}
