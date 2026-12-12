package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "trees",
    indices = [
        Index(value = ["createdFromSessionId"], unique = true)
    ]
)
data class TreeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val growthLevel: Int = 4, // 1: Seed, 2: Sprout, 3: Young Tree, 4: Mature Tree, 5: Ancient Large Tree
    val growthXP: Int = 0,
    val sessionDurationMinutes: Int = 25,
    val createdFromSessionId: Long = 0L,
    val species: String = "tree_default", // tree catalog ID or legacy species name
    val treeId: String = species,
    val completionStatus: String = "COMPLETED",
    val completedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = completedAt
) {
    val forestTreeId: Long get() = id
    val sourceSessionId: Long get() = createdFromSessionId
}
