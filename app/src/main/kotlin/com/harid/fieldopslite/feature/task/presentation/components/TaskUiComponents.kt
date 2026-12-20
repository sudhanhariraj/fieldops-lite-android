package com.harid.fieldopslite.feature.task.presentation.components

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsTheme
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.mapper.TaskListItemUiModel
import com.harid.fieldopslite.feature.task.presentation.mapper.labelResId

@Composable
fun LoadingStateContent(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun CenteredStatusMessage(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconResId: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(FieldOpsDimens.SpacingXl),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = FieldOpsDimens.MaxMessageWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
        ) {
            if (iconResId != null) {
                Surface(
                    modifier = Modifier.size(FieldOpsDimens.EmptyStateBadgeSize),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(iconResId),
                            contentDescription = null,
                            modifier = Modifier.size(FieldOpsDimens.EmptyStateIconSize),
                        )
                    }
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

@Composable
fun TaskStatusBadge(
    status: TaskStatus,
    modifier: Modifier = Modifier,
) {
    val extended = FieldOpsTheme.colors
    val (containerColor, contentColor, iconResId) = when (status) {
        TaskStatus.TODO -> Triple(extended.todoContainer, extended.onTodoContainer, null)
        TaskStatus.IN_PROGRESS -> Triple(
            extended.inProgressContainer,
            extended.onInProgressContainer,
            R.drawable.ic_play_arrow,
        )
        TaskStatus.COMPLETED -> Triple(
            extended.completedContainer,
            extended.onCompletedContainer,
            R.drawable.ic_check,
        )
    }
    StatusTagPill(
        text = stringResource(status.labelResId()),
        containerColor = containerColor,
        contentColor = contentColor,
        iconResId = iconResId,
        modifier = modifier,
    )
}

@Composable
fun TaskPriorityBadge(
    priority: TaskPriority,
    modifier: Modifier = Modifier,
) {
    val (containerColor, contentColor, iconResId) = when (priority) {
        TaskPriority.LOW -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            null,
        )
        TaskPriority.MEDIUM -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            null,
        )
        TaskPriority.HIGH -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            R.drawable.ic_flag,
        )
    }
    StatusTagPill(
        text = stringResource(priority.labelResId()),
        containerColor = containerColor,
        contentColor = contentColor,
        iconResId = iconResId,
        modifier = modifier,
    )
}

@Composable
fun OverdueBadge(modifier: Modifier = Modifier) {
    val extended = FieldOpsTheme.colors
    StatusTagPill(
        text = stringResource(R.string.badge_overdue),
        containerColor = extended.overdueContainer,
        contentColor = extended.onOverdueContainer,
        iconResId = R.drawable.ic_warning,
        modifier = modifier,
    )
}

@Composable
private fun StatusTagPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    @DrawableRes iconResId: Int? = null,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = FieldOpsDimens.SpacingSm,
                vertical = FieldOpsDimens.SpacingXs,
            ),
            horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (iconResId != null) {
                Icon(
                    painter = painterResource(iconResId),
                    contentDescription = null,
                    modifier = Modifier.size(FieldOpsDimens.IconXs),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
fun TaskSummaryCard(
    task: TaskListItemUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onStatusToggle: (() -> Unit)? = null,
) {
    val isCompleted = task.status == TaskStatus.COMPLETED
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = FieldOpsDimens.SpacingSm,
                    end = FieldOpsDimens.SpacingLg,
                    top = FieldOpsDimens.SpacingMd,
                    bottom = FieldOpsDimens.SpacingMd,
                ),
            horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
            verticalAlignment = Alignment.Top,
        ) {
            TaskStatusIndicator(
                status = task.status,
                onToggle = onStatusToggle,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = FieldOpsDimens.SpacingXs),
                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                    verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (task.isOverdue) {
                        OverdueBadge()
                    }
                    TaskStatusBadge(status = task.status)
                    TaskPriorityBadge(priority = task.priority)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_calendar),
                            contentDescription = null,
                            modifier = Modifier.size(FieldOpsDimens.IconXs),
                            tint = if (task.isOverdue) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = if (task.dueDateText != null) {
                                stringResource(R.string.task_due_date_prefix, task.dueDateText)
                            } else {
                                stringResource(R.string.task_no_due_date)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (task.isOverdue) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskStatusIndicator(
    status: TaskStatus,
    onToggle: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val extended = FieldOpsTheme.colors
    val toggleLabelResId = when (status) {
        TaskStatus.TODO -> R.string.cd_status_toggle_todo
        TaskStatus.IN_PROGRESS -> R.string.cd_status_toggle_in_progress
        TaskStatus.COMPLETED -> R.string.cd_status_toggle_completed
    }
    val toggleLabel = stringResource(toggleLabelResId)
    val interactiveModifier = if (onToggle != null) {
        Modifier
            .size(FieldOpsDimens.MinTouchTarget)
            .clickable(
                role = Role.Button,
                onClickLabel = toggleLabel,
                onClick = onToggle,
            )
            .semantics { contentDescription = toggleLabel }
    } else {
        Modifier.size(FieldOpsDimens.MinTouchTarget)
    }

    Box(
        modifier = modifier.then(interactiveModifier),
        contentAlignment = Alignment.Center,
    ) {
        when (status) {
            TaskStatus.TODO -> Surface(
                modifier = Modifier.size(FieldOpsDimens.StatusIndicatorCircleSize),
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(
                    width = FieldOpsDimens.StatusBorderWidth,
                    color = MaterialTheme.colorScheme.outline,
                ),
            ) {}
            TaskStatus.IN_PROGRESS -> Surface(
                modifier = Modifier.size(FieldOpsDimens.StatusIndicatorCircleSize),
                shape = CircleShape,
                color = extended.inProgressContainer,
                contentColor = extended.onInProgressContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play_arrow),
                        contentDescription = null,
                        modifier = Modifier.size(FieldOpsDimens.IconXs),
                    )
                }
            }
            TaskStatus.COMPLETED -> Surface(
                modifier = Modifier.size(FieldOpsDimens.StatusIndicatorCircleSize),
                shape = CircleShape,
                color = extended.completedContainer,
                contentColor = extended.onCompletedContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.size(FieldOpsDimens.IconXs),
                    )
                }
            }
        }
    }
}

@Preview(name = "Cards Light", showBackground = true)
@Preview(name = "Cards Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "Cards Large Font", fontScale = 2.0f, showBackground = true)
@Composable
private fun TaskSummaryCardsPreview() {
    FieldOpsLiteTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(FieldOpsDimens.SpacingLg),
                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
            ) {
                TaskSummaryCard(
                    task = TaskListItemUiModel(
                        id = "1",
                        title = "Inspect generator meter",
                        description = "Check primary substation readings",
                        priority = TaskPriority.HIGH,
                        status = TaskStatus.TODO,
                        dueDateText = "2026-12-16",
                        isOverdue = true,
                    ),
                    onClick = {},
                    onStatusToggle = {},
                )
                TaskSummaryCard(
                    task = TaskListItemUiModel(
                        id = "2",
                        title = "Replace coolant filter",
                        description = "Turbine bay B scheduled swap",
                        priority = TaskPriority.MEDIUM,
                        status = TaskStatus.IN_PROGRESS,
                        dueDateText = "2026-12-20",
                        isOverdue = false,
                    ),
                    onClick = {},
                    onStatusToggle = {},
                )
                TaskSummaryCard(
                    task = TaskListItemUiModel(
                        id = "3",
                        title = "Calibrate pressure valve",
                        description = "",
                        priority = TaskPriority.LOW,
                        status = TaskStatus.COMPLETED,
                        dueDateText = "2026-12-24",
                        isOverdue = false,
                    ),
                    onClick = {},
                    onStatusToggle = {},
                )
            }
        }
    }
}
