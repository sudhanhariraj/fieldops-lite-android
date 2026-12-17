package com.harid.fieldopslite.feature.task.domain.model

/** Task importance ordered from lowest ([LOW]) to highest ([HIGH]). */
enum class TaskPriority(val rank: Int) {
    LOW(1),
    MEDIUM(2),
    HIGH(3),
}
