package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PlayerProfile
import com.example.data.ShipSkin
import com.example.data.ShipSkinCatalog
import com.example.data.UiState
import com.example.game.drawShipSprite
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SolarGold
import com.example.ui.theme.VoidObsidian

@Composable
fun HangarScreen(
    profileState: UiState<PlayerProfile?>,
    onUnlockAndEquip: (skinId: String, cost: Int) -> Unit,
    onEquip: (skinId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    val balance = profile?.stardustBalance ?: 0L
    val unlocked = profile?.unlockedSkins ?: listOf(ShipSkinCatalog.Spark.id)
    val selectedId = profile?.selectedSkinId ?: ShipSkinCatalog.Spark.id

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Ангар кораблей",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Открывайте корпуса за звёздную пыль",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = SolarGold.copy(alpha = 0.16f),
                    modifier = Modifier.border(1.dp, SolarGold.copy(alpha = 0.45f), CircleShape)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Звёздная пыль",
                            tint = SolarGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$balance",
                            style = MaterialTheme.typography.labelLarge,
                            color = SolarGold
                        )
                    }
                }
            }
        }

        items(ShipSkinCatalog.all, key = { it.id }) { skin ->
            val isUnlocked = skin.id in unlocked
            val isSelected = skin.id == selectedId
            val canAfford = balance >= skin.cost

            ShipSkinCard(
                skin = skin,
                isUnlocked = isUnlocked,
                isSelected = isSelected,
                canAfford = canAfford,
                onAction = {
                    if (isUnlocked) {
                        if (!isSelected) onEquip(skin.id)
                    } else if (canAfford) {
                        onUnlockAndEquip(skin.id, skin.cost)
                    }
                }
            )
        }
    }
}

@Composable
private fun ShipSkinCard(
    skin: ShipSkin,
    isUnlocked: Boolean,
    isSelected: Boolean,
    canAfford: Boolean,
    onAction: () -> Unit
) {
    val borderColor = when {
        isSelected -> skin.primaryColor
        isUnlocked -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(modifier = Modifier.size(84.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = skin.primaryColor.copy(alpha = 0.22f),
                    radius = size.minDimension * 0.44f,
                    center = center,
                    style = Stroke(width = 2.5f)
                )
                drawShipSprite(
                    center = center,
                    radius = size.minDimension * 0.27f,
                    tiltDegrees = 0f,
                    skin = skin
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = skin.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Выбран",
                            tint = EmeraldShield,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = skin.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = CircleShape,
                    color = skin.primaryColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = skin.fireRateBonusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = skin.primaryColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                when {
                    isSelected -> {
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("skin_button_${skin.id}")
                        ) {
                            Text("В ангаре (активен)", color = EmeraldShield)
                        }
                    }
                    isUnlocked -> {
                        Button(
                            onClick = onAction,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonCyan,
                                contentColor = VoidObsidian
                            ),
                            modifier = Modifier.testTag("skin_button_${skin.id}")
                        ) {
                            Text("Выбрать", fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> {
                        Button(
                            onClick = onAction,
                            enabled = canAfford,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SolarGold,
                                contentColor = VoidObsidian
                            ),
                            modifier = Modifier.testTag("skin_button_${skin.id}")
                        ) {
                            Icon(
                                imageVector = if (canAfford) Icons.Filled.AutoAwesome else Icons.Filled.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Открыть · ${skin.cost}",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
