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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.model.Order
import com.example.model.ProductCategory
import com.example.model.StylePost
import com.example.ui.components.LuxuryArtworkImage
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.VerifiedPurchaseBadge
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.CrimsonAlert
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
fun MonStyleScreen(
    socialVm: SocialAndDatingViewModel,
    mainVm: DiasporaMainViewModel
) {
    val postsState by socialVm.stylePosts.collectAsStateWithLifecycle()
    val buyerOrdersState by mainVm.buyerOrders.collectAsStateWithLifecycle()
    val comments by socialVm.activeComments.collectAsStateWithLifecycle()

    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val myOrders = (buyerOrdersState as? UiState.Success)?.data.orEmpty()

    var selectedTag by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var commentDialogPost by remember { mutableStateOf<StylePost?>(null) }

    val filteredPosts = remember(posts, selectedTag) {
        if (selectedTag == null) posts else posts.filter { it.categoryTag == selectedTag }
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
                title = "Mon Style Diaspora",
                subtitle = "Looks authentiques, parfums et tenues de la communauté",
                trailing = {
                    Button(
                        onClick = { showCreateDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                        modifier = Modifier.testTag("new_style_post_button")
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Publier", style = MaterialTheme.typography.labelMedium)
                    }
                }
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedTag == null,
                        onClick = { selectedTag = null },
                        label = { Text("Tendances") }
                    )
                }
                items(ProductCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedTag == cat.name,
                        onClick = { selectedTag = if (selectedTag == cat.name) null else cat.name },
                        label = { Text(cat.labelFr) }
                    )
                }
            }
        }

        if (filteredPosts.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Soyez le premier à partager votre style", style = MaterialTheme.typography.titleMedium, color = IvoryWhite)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Publiez vos tenues, chaussures ou parfums préférés. Liez une commande réelle pour afficher automatiquement le badge « ACHAT VÉRIFIÉ ».",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )
                    }
                }
            }
        } else {
            items(filteredPosts, key = { it.id }) { post ->
                StylePostCard(
                    post = post,
                    onLike = { socialVm.likePost(post) },
                    onOpenComments = {
                        socialVm.selectPostForComments(post.id)
                        commentDialogPost = post
                    },
                    onReport = {
                        mainVm.reportFraud("STYLE_POST", post.id, "Signalement communauté Mon Style")
                    }
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateStylePostDialog(
            orders = myOrders,
            onPublish = { caption, tag, mediaType, mediaUri, linkedOrder ->
                socialVm.publishStylePost(caption, tag, mediaType, mediaUri, linkedOrder)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    commentDialogPost?.let { post ->
        var newComment by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                socialVm.selectPostForComments(null)
                commentDialogPost = null
            },
            containerColor = ObsidianSurface,
            title = { Text("Commentaires • ${post.authorName}", color = IvoryWhite) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (comments.isEmpty()) {
                        Text("Aucun commentaire pour le moment.", color = SoftSilver)
                    } else {
                        comments.forEach { c ->
                            Surface(color = ObsidianElevated, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(c.authorName, style = MaterialTheme.typography.labelMedium, color = ChampagneGoldBright)
                                    Text(c.text, style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newComment,
                        onValueChange = { newComment = it },
                        label = { Text("Ajouter un commentaire élégant") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newComment.isNotBlank()) {
                            socialVm.addComment(post, newComment)
                            newComment = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                ) { Text("Envoyer") }
            },
            dismissButton = {
                TextButton(onClick = {
                    socialVm.selectPostForComments(null)
                    commentDialogPost = null
                }) { Text("Fermer", color = SoftSilver) }
            }
        )
    }
}

@Composable
private fun StylePostCard(
    post: StylePost,
    onLike: () -> Unit,
    onOpenComments: () -> Unit,
    onReport: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(post.authorName, style = MaterialTheme.typography.titleMedium, color = IvoryWhite)
                    Text(post.categoryTag, style = MaterialTheme.typography.labelSmall, color = ChampagneGoldBright)
                }
                if (post.verifiedPurchase) {
                    VerifiedPurchaseBadge()
                }
            }

            if (post.mediaUri.isNotBlank()) {
                LuxuryArtworkImage(
                    imageKey = post.mediaUri,
                    contentDescription = post.caption,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            } else if (post.mediaType == "VIDEO") {
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PlayCircleOutline, contentDescription = "Vidéo style", tint = ChampagneGold, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Vidéo Lookbook Style", color = IvoryWhite)
                    }
                }
            }

            if (post.productTitle.isNotBlank()) {
                Text("Article porté : ${post.productTitle}", style = MaterialTheme.typography.labelMedium, color = EmeraldRoyal)
            }
            Text(post.caption, style = MaterialTheme.typography.bodyMedium, color = IvoryWhite)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onLike) {
                        Icon(Icons.Filled.Favorite, contentDescription = "J'aime", tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${post.likesCount}", color = IvoryWhite)
                    }
                    OutlinedButton(onClick = onOpenComments) {
                        Icon(Icons.Filled.ChatBubbleOutline, contentDescription = "Commentaires", tint = ChampagneGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${post.commentsCount}", color = IvoryWhite)
                    }
                }
                IconButton(onClick = onReport) {
                    Icon(Icons.Filled.Flag, contentDescription = "Signaler la publication", tint = SoftSilver)
                }
            }
        }
    }
}

@Composable
private fun CreateStylePostDialog(
    orders: List<Order>,
    onPublish: (String, String, String, String, Order?) -> Unit,
    onDismiss: () -> Unit
) {
    var caption by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ProductCategory.PARFUMS) }
    var mediaType by remember { mutableStateOf("PHOTO") }
    var mediaUri by remember { mutableStateOf("") }
    var linkedOrder by remember { mutableStateOf<Order?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) mediaUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("Publier sur Mon Style Diaspora", color = IvoryWhite) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Présentez votre tenue, chaussure ou parfum") },
                    modifier = Modifier.fillMaxWidth().testTag("style_caption_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ProductCategory.entries) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.labelFr) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mediaType == "PHOTO", onClick = { mediaType = "PHOTO" }, label = { Text("Photo") })
                    FilterChip(selected = mediaType == "VIDEO", onClick = { mediaType = "VIDEO" }, label = { Text("Vidéo") })
                }
                OutlinedButton(
                    onClick = {
                        val req = if (mediaType == "VIDEO") {
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        } else {
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        }
                        mediaPicker.launch(req)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (mediaUri.isBlank()) "Choisir média (Photo Picker)" else "Média sélectionné ✓", color = ChampagneGold)
                }

                if (orders.isNotEmpty()) {
                    Text("Lier une commande réelle (badge ACHAT VÉRIFIÉ) :", style = MaterialTheme.typography.labelMedium, color = ChampagneGoldBright)
                    orders.take(5).forEach { ord ->
                        FilterChip(
                            selected = linkedOrder?.id == ord.id,
                            onClick = { linkedOrder = if (linkedOrder?.id == ord.id) null else ord },
                            label = { Text(ord.productTitle) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (caption.trim().length >= 2) {
                        onPublish(caption, category.name, mediaType, mediaUri, linkedOrder)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                modifier = Modifier.testTag("publish_style_confirm_button")
            ) { Text("Publier") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler", color = SoftSilver) }
        }
    )
}
