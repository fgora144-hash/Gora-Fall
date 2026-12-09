package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.signOut
import com.example.data.UiState
import com.example.model.LoyaltyTier
import com.example.model.SupportedCurrency
import com.example.model.UserAccount
import com.example.model.UserPrivateContact
import com.example.model.safeEnum
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.EmeraldRoyal
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.SoftSilver
import com.example.ui.viewmodel.DiasporaMainViewModel

@Composable
fun ProfileSettingsScreen(
    viewModel: DiasporaMainViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val userState by viewModel.userAccount.collectAsStateWithLifecycle()
    val contactState by viewModel.privateContact.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()

    val account = (userState as? UiState.Success)?.data ?: UserAccount(
        userId = viewModel.currentUserId,
        displayName = viewModel.currentUserName
    )
    val contact = (contactState as? UiState.Success)?.data ?: UserPrivateContact(
        userId = viewModel.currentUserId,
        email = viewModel.currentUserEmail
    )

    var displayName by remember(account.displayName) { mutableStateOf(account.displayName) }
    var country by remember(account.country) { mutableStateOf(account.country) }
    var currency by remember(account.preferredCurrency) {
        mutableStateOf(safeEnum(account.preferredCurrency, SupportedCurrency.EUR))
    }
    var phone by remember(contact.phone) { mutableStateOf(contact.phone) }
    var shippingAddress by remember(contact.shippingAddress) { mutableStateOf(contact.shippingAddress) }

    val tier = safeEnum(account.loyaltyTier, LoyaltyTier.BRONZE)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LuxurySectionHeader(
                title = "Compte & Sécurité",
                subtitle = "Données personnelles isolées, fidélité et préférences"
            )
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, ChampagneGold), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = ChampagneGold)
                        Spacer(Modifier.width(8.dp))
                        Text("Programme de Fidélité : ${tier.label}", style = MaterialTheme.typography.titleMedium, color = ChampagneGoldBright)
                    }
                    Text("${account.loyaltyPoints} points accumulés • Bonus remise membre : +${tier.bonusDiscountPercent}%", style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
                    if (isAdmin) {
                        Surface(color = EmeraldContainer, shape = RoundedCornerShape(8.dp)) {
                            Text("RÔLE : PROPRIÉTAIRE / ADMINISTRATEUR PRINCIPAL", style = MaterialTheme.typography.labelSmall, color = EmeraldRoyal, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, ObsidianOutline), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Profil & Coordonnées Privées", style = MaterialTheme.typography.titleMedium, color = IvoryWhite)
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Nom affiché") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Pays de résidence") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Téléphone (stockage privé)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = shippingAddress, onValueChange = { shippingAddress = it }, label = { Text("Adresse de livraison (stockage privé)") }, modifier = Modifier.fillMaxWidth())

                    Text("Devise d'affichage :", style = MaterialTheme.typography.labelMedium, color = IvoryWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SupportedCurrency.entries.forEach { c ->
                            FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.name) })
                        }
                    }

                    Button(
                        onClick = { viewModel.updateUserPreferences(displayName, country, currency, phone, shippingAddress) },
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                        modifier = Modifier.fillMaxWidth().testTag("save_profile_button")
                    ) { Text("Enregistrer mes préférences") }
                }
            }
        }

        item {
            Surface(color = ObsidianCard, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, ObsidianOutline), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = EmeraldRoyal)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Sécurité technique active : chiffrement TLS, règles Firestore zéro-confiance, App Check et séparation stricte des PII.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldMint
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { signOut(credentialManager, scope) },
                border = BorderStroke(1.dp, CrimsonAlert),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Se déconnecter", tint = CrimsonAlert)
                Spacer(Modifier.width(8.dp))
                Text("Se déconnecter en toute sécurité", color = CrimsonAlert)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
