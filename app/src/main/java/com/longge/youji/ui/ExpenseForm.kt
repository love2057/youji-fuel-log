package com.longge.youji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longge.youji.data.AppData
import com.longge.youji.data.ExpenseRecord
import com.longge.youji.data.Options

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseFormScreen(
    data: AppData,
    vehicleId: String,
    editId: String?,
    onNewId: () -> String,
    onSave: (ExpenseRecord) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
) {
    val existing = editId?.let { id -> data.expenses.firstOrNull { it.id == id } }

    var time by remember { mutableStateOf(existing?.time ?: System.currentTimeMillis()) }
    var category by remember { mutableStateOf(existing?.category ?: Options.EXPENSE_CATEGORIES.first()) }
    var amount by remember { mutableStateOf(existing?.let { Fmt.plain(it.amount) } ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val amountVal = Fmt.parseDouble(amount) ?: 0.0
    val canSave = amountVal > 0.0

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (editId == null) "记一笔支出" else "编辑支出",
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (editId != null) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "删除")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
        bottomBar = {
            SaveBar(enabled = canSave, text = if (editId == null) "保存" else "保存修改") {
                onSave(
                    ExpenseRecord(
                        id = existing?.id ?: onNewId(),
                        vehicleId = vehicleId,
                        time = time,
                        category = category,
                        amount = amountVal,
                        note = note.trim(),
                    )
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clickable { showDatePicker = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("日期", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.weight(1f))
                    Text(
                        Fmt.full(time),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Hairline(verticalPadding = 0)
                Spacer(Modifier.height(14.dp))
                Text(
                    "支出类别",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(10.dp))
                CategoryGrid(
                    selected = category,
                    onSelect = { category = it },
                )
            }

            SectionCard {
                FieldBox(
                    label = "金额",
                    value = amount,
                    onValueChange = { amount = Fmt.sanitizeDecimal(it) },
                    suffix = "元",
                    placeholder = "0.00",
                    required = true,
                    emphasize = true,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "只填这一笔实际花掉的钱，会直接计入总支出。",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionCard {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注") },
                    placeholder = { Text("可选，比如换了机油机滤") },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                )
            }

            Spacer(Modifier.height(6.dp))
        }
    }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = time)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { picked ->
                        val zone = java.time.ZoneId.systemDefault()
                        val date = java.time.Instant.ofEpochMilli(picked)
                            .atZone(java.time.ZoneOffset.UTC).toLocalDate()
                        val time0 = java.time.Instant.ofEpochMilli(time).atZone(zone).toLocalTime()
                        time = date.atTime(time0).atZone(zone).toInstant().toEpochMilli()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = dpState)
        }
    }

    if (showDeleteConfirm && editId != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这条支出？") },
            text = { Text("删除后无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(editId)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}

/** 2 列类别选择网格，格子够大 */
@Composable
private fun CategoryGrid(
    selected: String,
    onSelect: (String) -> Unit,
) {
    val items = Options.EXPENSE_CATEGORIES
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { cat ->
                    val active = cat == selected
                    Box(
                        Modifier
                            .weight(1f)
                            .height(54.dp)
                            .background(
                                if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { onSelect(cat) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            cat,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
