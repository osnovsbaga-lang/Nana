package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

data class ShipSkin(
    val id: String,
    val name: String,
    val subtitle: String,
    val cost: Int,
    val primaryColor: Color,
    val secondaryColor: Color,
    val trailColor: Color,
    val fireRateBonusLabel: String
)

object ShipSkinCatalog {
    val Spark = ShipSkin(
        id = "spark",
        name = "Искра-01",
        subtitle = "Сбалансированный перехватчик с циановым плазменным ядром",
        cost = 0,
        primaryColor = Color(0xFF00E5FF),
        secondaryColor = Color(0xFF80F4FF),
        trailColor = Color(0xFF00B8D4),
        fireRateBonusLabel = "Базовый"
    )

    val Phoenix = ShipSkin(
        id = "phoenix",
        name = "Феникс",
        subtitle = "Огненный корпус с горячим маджентово-золотым шлейфом",
        cost = 120,
        primaryColor = Color(0xFFFF2E93),
        secondaryColor = Color(0xFFFFD166),
        trailColor = Color(0xFFFF5E7E),
        fireRateBonusLabel = "+10% заряд Новы"
    )

    val Cryo = ShipSkin(
        id = "cryo",
        name = "Крио-Вектор",
        subtitle = "Ледяной кристаллический истребитель с изумрудным щитом",
        cost = 250,
        primaryColor = Color(0xFF22F3A6),
        secondaryColor = Color(0xFF7BFFDC),
        trailColor = Color(0xFF00C98D),
        fireRateBonusLabel = "+15% длит. баффов"
    )

    val Singularity = ShipSkin(
        id = "singularity",
        name = "Сингулярность",
        subtitle = "Элитный гравитационный крейсер с солнечным ореолом",
        cost = 500,
        primaryColor = Color(0xFFFFD166),
        secondaryColor = Color(0xFFA855F7),
        trailColor = Color(0xFFFFA500),
        fireRateBonusLabel = "+15% скорость залпа"
    )

    val all: List<ShipSkin> = listOf(Spark, Phoenix, Cryo, Singularity)
    val validIds: Set<String> = all.map { it.id }.toSet()

    fun byId(id: String): ShipSkin = all.firstOrNull { it.id == id } ?: Spark
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Пилот",
    val bestScore: Long = 0L,
    val bestWave: Long = 1L,
    val totalRuns: Long = 0L,
    val stardustBalance: Long = 0L,
    val selectedSkinId: String = ShipSkinCatalog.Spark.id,
    val unlockedSkins: List<String> = listOf(ShipSkinCatalog.Spark.id),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val score: Long = 0L,
    val wave: Long = 1L,
    val maxCombo: Long = 1L,
    val stardustEarned: Long = 0L,
    val skinId: String = ShipSkinCatalog.Spark.id,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pilotName: String = "Пилот",
    val bestScore: Long = 0L,
    val bestWave: Long = 1L,
    val skinId: String = ShipSkinCatalog.Spark.id,
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class GameSettings(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val relativeControl: Boolean = true
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
