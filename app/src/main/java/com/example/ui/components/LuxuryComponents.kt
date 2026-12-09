package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.SupportedCurrency
import com.example.model.safeEnum
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.ChampagneGoldContainer
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.EmeraldRoyal
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.SoftSilver
import java.util.Locale

fun formatCurrency(amountEur: Double, currencyCode: String): String {
    val currency = safeEnum(currencyCode, SupportedCurrency.EUR)
    val converted = amountEur * currency.rateFromEur
    return String.format(Locale.FRANCE, "%.2f %s", converted, currency.symbol)
}

@Composable
fun DiasporaWordmark(
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(ChampagneGold, EmeraldRoyal))
                    )
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "DIASPORA LUX",
                style = MaterialTheme.typography.headlineMedium.copy(
                    letterSpacing = 2.4.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = ChampagneGold
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = SoftSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VerifiedSellerBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        modifier = modifier,
        color = EmeraldContainer,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, EmeraldRoyal.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = "Vendeur vérifié Diaspora Lux",
                tint = EmeraldRoyal,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (compact) "VENDEUR VÉRIFIÉ" else "VENDEUR VÉRIFIÉ DIASPORA LUX",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldMint,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun VerifiedPurchaseBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = ChampagneGoldContainer,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.75f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = "Achat vérifié",
                tint = ChampagneGoldBright,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "ACHAT VÉRIFIÉ",
                style = MaterialTheme.typography.labelSmall,
                color = ChampagneGoldBright,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SponsoredBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = AmberContainer,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Campaign,
                contentDescription = "Contenu sponsorisé",
                tint = AmberGold,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "SPONSORISÉ",
                style = MaterialTheme.typography.labelSmall,
                color = AmberGold
            )
        }
    }
}

@Composable
fun LuxurySectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = IvoryWhite
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSilver
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun LuxuryStatCard(
    label: String,
    value: String,
    accentColor: Color = ChampagneGold,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = SoftSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun StatusPill(status: String) {
    val (bg, fg) = when (status.uppercase()) {
        "VERIFIED", "APPROVED", "CONFIRMED", "DELIVERED", "ACCEPTED", "COMPLETED", "SAIN", "VISIBLE" ->
            EmeraldContainer to EmeraldRoyal
        "PENDING", "PENDING_REVIEW", "PAID", "PREPARING", "SHIPPED", "OPEN", "A_VERIFIER" ->
            AmberContainer to AmberGold
        else ->
            Color(0xFF3E1417) to CrimsonAlert
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.6f))
    ) {
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun LuxuryArtworkImage(
    imageKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val drawableRes = when (imageKey) {
        "img_hero_diaspora" -> R.drawable.img_hero_diaspora_1796765363452
        "img_cat_parfum" -> R.drawable.img_cat_parfum_1796765364484
        "img_cat_mode" -> R.drawable.img_cat_mode_1796765364899
        "img_cat_souliers" -> R.drawable.img_cat_souliers_1796765363624
        else -> null
    }
    Box(
        modifier = modifier.background(ObsidianBlack),
        contentAlignment = Alignment.Center
    ) {
        if (drawableRes != null) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else if (imageKey.startsWith("content://") || imageKey.startsWith("http")) {
            AsyncImage(
                model = imageKey,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.img_cat_parfum_1796765364484),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}
