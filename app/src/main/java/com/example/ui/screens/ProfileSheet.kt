package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.ASSIUT_DAIRUT_LOCATIONS
import com.example.model.SellerVerification
import com.example.model.RewardWallet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileBottomSheet(
    userEmail: String?,
    currentName: String,
    currentGovernorate: String,
    currentPhone: String,
    myListingsCount: Int,
    myPurchasesCount: Int,
    sellerVerification: SellerVerification? = null,
    rewardWallet: RewardWallet? = null,
    onSubmitSellerVerification: (documentType: String, documentReference: String) -> Unit = { _, _ -> },
    isAdminUser: Boolean = false,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onOpenAdminDashboard: () -> Unit = {},
    onOpenBrokerDashboard: () -> Unit = {},
    onSaveProfile: (name: String, governorate: String, phone: String?) -> Unit,
    onSignOut: () -> Unit
) {
    var displayName by remember(currentName) { mutableStateOf(currentName) }
    var governorate by remember(currentGovernorate) {
        mutableStateOf(
            currentGovernorate.takeIf { listOf("ملوي", "ديروط", "أسيوط", "ديرمواس").any(it::contains) }
                ?: "ملوي - المدينة"
        )
    }
    var phone by remember(currentPhone) { mutableStateOf(currentPhone) }
    var govExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var verificationType by remember { mutableStateOf("رابط حساب اجتماعي") }
    var verificationReference by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "حسابي في مستعملك",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }


            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("نقاط مستعملك", style = MaterialTheme.typography.titleMedium)
                    Text("${rewardWallet?.pointsBalance ?: 0} نقطة", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text("إجمالي النقاط المكتسبة: ${rewardWallet?.lifetimePoints ?: 0}", style = MaterialTheme.typography.bodySmall)
                }
            }

            HorizontalDivider()
            Text("توثيق حساب البائع", style = MaterialTheme.typography.titleMedium)
            Text(
                when (sellerVerification?.status) {
                    "PENDING" -> "طلب التوثيق قيد المراجعة."
                    "VERIFIED" -> "حسابك موثق."
                    "REJECTED" -> "تم رفض الطلب. تواصلي مع الدعم لمعرفة السبب."
                    else -> "قدمي رابطًا عامًا يثبت نشاط المتجر. لا ترسلي كلمات مرور أو أرقام بطاقات."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (sellerVerification == null || sellerVerification.status == "REJECTED") {
                OutlinedTextField(
                    value = verificationType,
                    onValueChange = { verificationType = it.take(40) },
                    label = { Text("نوع الإثبات") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = verificationReference,
                    onValueChange = { verificationReference = it.take(500) },
                    label = { Text("رابط الإثبات العام") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onSubmitSellerVerification(verificationType, verificationReference) },
                    enabled = !isSubmitting && verificationType.trim().length >= 2 && verificationReference.trim().length >= 5,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("إرسال طلب التوثيق") }
            }

            if (isAdminUser) {
                Button(
                    onClick = onOpenAdminDashboard,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("profile_open_admin_button")
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("لوحة المالك والأرباح")
                }
            }

            OutlinedButton(
                onClick = onOpenBrokerDashboard,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_open_broker_button")
            ) {
                Icon(Icons.Filled.Handshake, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("لوحة الوسيط بالعمولة")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "$myListingsCount",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "إعلاناتي",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "$myPurchasesCount",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "مشترياتي",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it; validationError = null },
                label = { Text("الاسم الظاهر في المتجر") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            ExposedDropdownMenuBox(
                expanded = govExpanded,
                onExpandedChange = { govExpanded = !govExpanded }
            ) {
                OutlinedTextField(
                    value = governorate,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("المنطقة الافتراضية") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = govExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = govExpanded,
                    onDismissRequest = { govExpanded = false }
                ) {
                    ASSIUT_DAIRUT_LOCATIONS.forEach { gov ->
                        DropdownMenuItem(
                            text = { Text(gov) },
                            onClick = {
                                governorate = gov
                                govExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it; validationError = null },
                label = { Text("رقم الموبايل الافتراضي (اختياري)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val cleanName = displayName.trim()
                    val cleanPhone = phone.trim().takeIf { it.isNotEmpty() }
                    when {
                        cleanName.length !in 1..60 ->
                            validationError = "الاسم يجب أن يكون بين ١ و٦٠ حرفاً"
                        cleanPhone != null && cleanPhone.length !in 8..20 ->
                            validationError = "رقم الهاتف يجب أن يكون بين ٨ و٢٠ رقماً"
                        else -> onSaveProfile(cleanName, governorate, cleanPhone)
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("حفظ البيانات")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تسجيل الخروج")
            }
        }
    }
}
