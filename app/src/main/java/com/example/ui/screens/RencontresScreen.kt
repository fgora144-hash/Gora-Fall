package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.model.DatingProfile
import com.example.model.DatingRequest
import com.example.model.RelationshipGoal
import com.example.model.safeEnum
import com.example.ui.components.LuxuryArtworkImage
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.EmeraldRoyal
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SoftSilver
import com.example.ui.viewmodel.DiasporaMainViewModel
import com.example.ui.viewmodel.SocialAndDatingViewModel

@Composable
fun RencontresScreen(
    socialVm: SocialAndDatingViewModel,
    mainVm: DiasporaMainViewModel
) {
    val myProfileState by socialVm.myDatingProfile.collectAsStateWithLifecycle()
    val profilesState by socialVm.verifiedDatingProfiles.collectAsStateWithLifecycle()
    val requestsState by socialVm.myDatingRequests.collectAsStateWithLifecycle()
    val activeMessages by socialVm.activeMessages.collectAsStateWithLifecycle()
    val compatibility by socialVm.compatibilityResult.collectAsStateWithLifecycle()
    val compatibilityLoading by socialVm.compatibilityLoading.collectAsStateWithLifecycle()

    val myProfile = (myProfileState as? UiState.Success)?.data
    val allVerifiedProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val myRequests = (requestsState as? UiState.Success)?.data.orEmpty()

    val blockedIds = remember(myRequests) {
        myRequests.filter { it.status == "BLOCKED" }.flatMap { it.participantIds }.toSet()
    }
    val discoverProfiles = remember(allVerifiedProfiles, blockedIds, socialVm.currentUserId) {
        allVerifiedProfiles.filter { it.userId != socialVm.currentUserId && it.userId !in blockedIds }
    }

    var searchQuery by remember { mutableStateOf("") }
    var goalFilter by remember { mutableStateOf<RelationshipGoal?>(null) }
    var showProfileEditor by remember { mutableStateOf(false) }
    var requestTarget by remember { mutableStateOf<DatingProfile?>(null) }
    var activeChatRequest by remember { mutableStateOf<DatingRequest?>(null) }

    val filteredProfiles = remember(discoverProfiles, searchQuery, goalFilter) {
        discoverProfiles.filter { p ->
            val q = searchQuery.trim().lowercase()
            val matchText = q.isEmpty() || p.country.lowercase().contains(q) ||
                p.city.lowercase().contains(q) || p.profession.lowercase().contains(q) ||
                p.interests.any { it.lowercase().contains(q) }
            val matchGoal = goalFilter == null || p.relationshipGoal == goalFilter?.name
            matchText && matchGoal
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LuxurySectionHeader(
                title = "Diaspora Rencontres Sérieuses",
                subtitle = "Espace indépendant réservé aux adultes (18+) • Mariage & relations durables",
                trailing = {
                    OutlinedButton(
                        onClick = { showProfileEditor = true },
                        border = BorderStroke(1.dp, ChampagneGold),
                        modifier = Modifier.testTag("edit_dating_profile_button")
                    ) {
                        Text(if (myProfile == null) "Créer profil" else "Mon profil", color = ChampagneGold)
                    }
                }
            )
        }

        if (myProfile != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, if (myProfile.verificationStatus == "VERIFIED") EmeraldRoyal else ChampagneGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${myProfile.displayName}, ${myProfile.age} ans", style = MaterialTheme.typography.titleMedium, color = IvoryWhite)
                            StatusPill(myProfile.verificationStatus)
                        }
                        Text("${myProfile.city}, ${myProfile.country} • ${myProfile.profession}", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                        Text(
                            safeEnum(myProfile.relationshipGoal, RelationshipGoal.RELATION_SERIEUSE).label,
                            style = MaterialTheme.typography.labelMedium,
                            color = ChampagneGoldBright
                        )
                    }
                }
            }
        } else {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Section Indépendante & Confidentielle (18+)", style = MaterialTheme.typography.titleMedium, color = IvoryWhite)
                        Text(
                            "Créez votre profil sérieux (pays, profession, langues, valeurs, projet de mariage ou relation durable). Tous les profils sont vérifiés par l'administration.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )
                        Button(
                            onClick = { showProfileEditor = true },
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                        ) { Text("Compléter mon profil Rencontres") }
                    }
                }
            }
        }

        // Contact requests & active threads
        if (myRequests.isNotEmpty()) {
            item {
                Text("Demandes de contact & Messagerie (${myRequests.size})", style = MaterialTheme.typography.titleLarge, color = IvoryWhite)
            }
            items(myRequests, key = { it.id }) { req ->
                val isReceiver = req.receiverId == socialVm.currentUserId
                val partnerName = if (isReceiver) req.senderName else req.receiverName
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(partnerName, style = MaterialTheme.typography.titleSmall, color = IvoryWhite)
                            StatusPill(req.status)
                        }
                        Text(req.introMessage, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isReceiver && req.status == "PENDING") {
                                Button(
                                    onClick = { socialVm.respondToRequest(req.id, "ACCEPTED") },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack)
                                ) { Text("Accepter", style = MaterialTheme.typography.labelSmall) }
                                OutlinedButton(onClick = { socialVm.respondToRequest(req.id, "DECLINED") }) {
                                    Text("Décliner", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                                }
                            }
                            if (req.status == "ACCEPTED") {
                                Button(
                                    onClick = {
                                        socialVm.selectDatingThread(req.id)
                                        activeChatRequest = req
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Messagerie", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (req.status != "BLOCKED") {
                                OutlinedButton(onClick = { socialVm.respondToRequest(req.id, "BLOCKED", "Utilisateur bloqué") }) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Bloquer", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search & Filter Verified Profiles
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filtrer par pays, ville, profession ou centre d'intérêt...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ChampagneGold) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(selected = goalFilter == null, onClick = { goalFilter = null }, label = { Text("Tous projets") })
                }
                items(RelationshipGoal.entries) { g ->
                    FilterChip(
                        selected = goalFilter == g,
                        onClick = { goalFilter = if (goalFilter == g) null else g },
                        label = { Text(g.label) }
                    )
                }
            }
        }

        if (filteredProfiles.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Aucun profil vérifié disponible pour ce filtre", style = MaterialTheme.typography.titleMedium, color = IvoryWhite)
                        Text(
                            "Les profils apparaissent uniquement après vérification administrative afin de garantir des échanges authentiques et sérieux.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )
                    }
                }
            }
        } else {
            items(filteredProfiles, key = { it.userId }) { profile ->
                DatingProfileDiscoveryCard(
                    profile = profile,
                    myProfile = myProfile,
                    compatibility = if (compatibility?.first == profile.userId) compatibility?.second else null,
                    compatibilityLoading = compatibilityLoading,
                    onCheckAi = {
                        if (myProfile != null) socialVm.checkCompatibilityWithAi(myProfile, profile)
                    },
                    onRequestContact = { requestTarget = profile },
                    onReport = {
                        mainVm.reportFraud("DATING_PROFILE", profile.userId, "Signalement profil Rencontres")
                    }
                )
            }
        }
    }

    if (showProfileEditor) {
        DatingProfileEditorDialog(
            existing = myProfile,
            defaultName = socialVm.currentUserName,
            onSave = { name, age, country, city, prof, langs, ints, goal, bio, photo, adult ->
                socialVm.saveDatingProfile(myProfile, name, age, country, city, prof, langs, ints, goal, bio, photo, adult)
                showProfileEditor = false
            },
            onDismiss = { showProfileEditor = false }
        )
    }

    requestTarget?.let { target ->
        var intro by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { requestTarget = null },
            containerColor = ObsidianSurface,
            title = { Text("Demande de contact • ${target.displayName}", color = IvoryWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Présentez votre démarche sérieuse avec respect :", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                    OutlinedTextField(
                        value = intro,
                        onValueChange = { intro = it },
                        label = { Text("Message d'introduction") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (intro.trim().length >= 2) {
                            socialVm.sendContactRequest(target, intro)
                            requestTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                ) { Text("Envoyer la demande") }
            },
            dismissButton = {
                TextButton(onClick = { requestTarget = null }) { Text("Annuler", color = SoftSilver) }
            }
        )
    }

    activeChatRequest?.let { req ->
        var messageText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                socialVm.selectDatingThread(null)
                activeChatRequest = null
            },
            containerColor = ObsidianSurface,
            title = { Text("Messagerie Sécurisée", color = IvoryWhite) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeMessages.isEmpty()) {
                        Text("Démarrez votre échange en toute sérénité.", color = SoftSilver)
                    } else {
                        activeMessages.forEach { msg ->
                            val mine = msg.senderId == socialVm.currentUserId
                            Surface(
                                color = if (mine) EmeraldContainer else ObsidianElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = ChampagneGoldBright)
                                    Text(msg.text, style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        label = { Text("Votre message") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (messageText.isNotBlank()) {
                            socialVm.sendMessage(req, messageText)
                            messageText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack)
                ) { Text("Envoyer") }
            },
            dismissButton = {
                TextButton(onClick = {
                    socialVm.selectDatingThread(null)
                    activeChatRequest = null
                }) { Text("Fermer", color = SoftSilver) }
            }
        )
    }
}

@Composable
private fun DatingProfileDiscoveryCard(
    profile: DatingProfile,
    myProfile: DatingProfile?,
    compatibility: com.example.ai.CompatibilityAssessment?,
    compatibilityLoading: Boolean,
    onCheckAi: () -> Unit,
    onRequestContact: () -> Unit,
    onReport: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (profile.photoKey.isNotBlank()) {
                LuxuryArtworkImage(
                    imageKey = profile.photoKey,
                    contentDescription = profile.displayName,
                    modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(12.dp))
                )
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${profile.displayName}, ${profile.age} ans", style = MaterialTheme.typography.titleLarge, color = IvoryWhite)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.Verified, contentDescription = "Profil vérifié", tint = EmeraldRoyal, modifier = Modifier.size(18.dp))
                }
                Text(
                    safeEnum(profile.relationshipGoal, RelationshipGoal.RELATION_SERIEUSE).label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGoldBright
                )
            }
            Text("${profile.city}, ${profile.country} • ${profile.profession}", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
            Text("Langues: ${profile.languages.joinToString()} • Intérêts: ${profile.interests.joinToString()}", style = MaterialTheme.typography.labelSmall, color = EmeraldMint)
            Text(profile.bio, style = MaterialTheme.typography.bodyMedium, color = SoftSilver)

            compatibility?.let { comp ->
                Surface(color = EmeraldContainer, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, EmeraldRoyal)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Compatibilité IA : ${comp.scorePercent}%", style = MaterialTheme.typography.labelMedium, color = EmeraldRoyal)
                        Text(comp.highlights, style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
                        Text("Conseil: ${comp.advice}", style = MaterialTheme.typography.labelSmall, color = ChampagneGoldBright)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRequestContact,
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Contacter", style = MaterialTheme.typography.labelSmall)
                }
                if (myProfile != null) {
                    OutlinedButton(
                        onClick = onCheckAi,
                        enabled = !compatibilityLoading,
                        border = BorderStroke(1.dp, EmeraldRoyal)
                    ) {
                        if (compatibilityLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = EmeraldRoyal, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("IA", style = MaterialTheme.typography.labelSmall, color = EmeraldRoyal)
                    }
                }
                OutlinedButton(onClick = onReport) {
                    Icon(Icons.Filled.Flag, contentDescription = "Signaler", tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun DatingProfileEditorDialog(
    existing: DatingProfile?,
    defaultName: String,
    onSave: (String, Long, String, String, String, List<String>, List<String>, RelationshipGoal, String, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var displayName by remember { mutableStateOf(existing?.displayName ?: defaultName) }
    var ageText by remember { mutableStateOf((existing?.age ?: 28L).toString()) }
    var country by remember { mutableStateOf(existing?.country ?: "France") }
    var city by remember { mutableStateOf(existing?.city ?: "Paris") }
    var profession by remember { mutableStateOf(existing?.profession ?: "") }
    var languagesText by remember { mutableStateOf(existing?.languages?.joinToString(", ") ?: "Français, Anglais") }
    var interestsText by remember { mutableStateOf(existing?.interests?.joinToString(", ") ?: "Culture, Voyages, Famille") }
    var goal by remember { mutableStateOf(safeEnum(existing?.relationshipGoal, RelationshipGoal.MARIAGE)) }
    var bio by remember { mutableStateOf(existing?.bio ?: "") }
    var photoUri by remember { mutableStateOf(existing?.photoKey ?: "") }
    var adultConfirmed by remember { mutableStateOf(existing?.adultConfirmed ?: false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) photoUri = uri.toString() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("Profil Rencontres Sérieuses (18+)", color = IvoryWhite) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Prénom / Pseudonyme") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = ageText, onValueChange = { ageText = it }, label = { Text("Âge (18+)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Pays") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Ville") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = profession, onValueChange = { profession = it }, label = { Text("Profession") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = languagesText, onValueChange = { languagesText = it }, label = { Text("Langues parlées (virgules)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = interestsText, onValueChange = { interestsText = it }, label = { Text("Centres d'intérêt (virgules)") }, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RelationshipGoal.entries) { g ->
                        FilterChip(selected = goal == g, onClick = { goal = g }, label = { Text(g.label) })
                    }
                }
                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Présentation sérieuse (10+ car.)") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (photoUri.isBlank()) "Ajouter photo de profil (Photo Picker)" else "Photo sélectionnée ✓", color = ChampagneGold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = adultConfirmed, onCheckedChange = { adultConfirmed = it })
                    Text("Je certifie être majeur(e) (18+) et rechercher une relation sérieuse.", style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val age = ageText.toLongOrNull() ?: 0L
                    val langs = languagesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val ints = interestsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    if (adultConfirmed && age >= 18L && bio.trim().length >= 10 && profession.isNotBlank()) {
                        onSave(displayName, age, country, city, profession, langs, ints, goal, bio, photoUri, true)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) { Text("Enregistrer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler", color = SoftSilver) }
        }
    )
}
