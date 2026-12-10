package com.example.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class DailyReportWithItems(
    @Embedded val report: DailyReportEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "reportId"
    )
    val items: List<DailySaleItemEntity>
)
