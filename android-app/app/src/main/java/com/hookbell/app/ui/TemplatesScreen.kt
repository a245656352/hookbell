package com.hookbell.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.data.CreateTemplateRequest
import com.hookbell.app.ui.theme.IosColors

@Composable
fun TemplatesScreen(
    uiState: HookBellUiState,
    showCreateDialog: Boolean,
    onDismissCreateDialog: () -> Unit,
    onCreateTemplate: (CreateTemplateRequest) -> Unit,
    onDeleteTemplate: (String) -> Unit
) {
    val ios = IosColors
    var confirmDeleteTpl by remember { mutableStateOf<com.hookbell.app.data.TemplateRule?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(uiState.templates, key = { it.id }) { tpl ->
            IosGroupedCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp, vertical = 13.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = tpl.name,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = ios.label
                            )
                            if (tpl.isBuiltin == 1) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(ios.blue.copy(alpha = 0.13f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "内置",
                                        color = ios.blue,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        if (tpl.isBuiltin == 0) {
                            Text(
                                text = "删除",
                                color = ios.red,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.clickable { confirmDeleteTpl = tpl }
                            )
                        }
                    }

                    if (tpl.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tpl.description,
                            fontSize = 13.sp,
                            color = ios.secondaryLabel
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(ios.groupedBackground)
                            .padding(horizontal = 11.dp, vertical = 9.dp)
                    ) {
                        val summary = buildString {
                            appendLine("标题: ${tpl.titleTemplate}")
                            appendLine("正文: ${tpl.bodyTemplate}")
                            appendLine("优先级: ${tpl.priorityTemplate}")
                            if (tpl.urlTemplate.isNotBlank()) appendLine("链接: ${tpl.urlTemplate}")
                            if (tpl.copyTemplate.isNotBlank()) appendLine("复制: ${tpl.copyTemplate}")
                            if (tpl.copyRegex.isNotBlank()) append("正则: ${tpl.copyRegex}")
                        }.trim()
                        Text(
                            text = summary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            lineHeight = 17.sp,
                            color = ios.label.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var titleTpl by remember { mutableStateOf("{{payload.title || channel.name}}") }
        var bodyTpl by remember { mutableStateOf("{{payload.message || payload.body || rawBody}}") }
        var priorityTpl by remember { mutableStateOf("{{payload.priority || channel.default_priority}}") }
        var urlTpl by remember { mutableStateOf("{{payload.url || payload.link}}") }
        var copyTpl by remember { mutableStateOf("{{payload.code}}") }
        var copyRegex by remember { mutableStateOf("(?:验证码|code)[^0-9]{0,6}(\\d{4,8})") }

        AlertDialog(
            onDismissRequest = onDismissCreateDialog,
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = { Text("新建解析模板", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ios.label) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ios.groupedBackground)
                    ) {
                        Column {
                            IosLabeledInputRow("名称", name, { name = it }, "自定义模板名称", labelWidth = 56.dp)
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow("简介", desc, { desc = it }, "可选描述", labelWidth = 56.dp)
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow("标题", titleTpl, { titleTpl = it }, "{{payload.title}}", labelWidth = 56.dp, singleLine = false)
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow("正文", bodyTpl, { bodyTpl = it }, "{{payload.body}}", labelWidth = 56.dp, singleLine = false)
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow("优先级", priorityTpl, { priorityTpl = it }, "{{payload.priority}}", labelWidth = 56.dp, singleLine = false)
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow("链接", urlTpl, { urlTpl = it }, "{{payload.url}}", labelWidth = 56.dp, singleLine = false)
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow("复制", copyTpl, { copyTpl = it }, "{{payload.code}}", labelWidth = 56.dp, singleLine = false)
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow("正则", copyRegex, { copyRegex = it }, "验证码正则", labelWidth = 56.dp, singleLine = false)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreateTemplate(
                                CreateTemplateRequest(
                                    name = name.trim(),
                                    description = desc.trim(),
                                    titleTemplate = titleTpl,
                                    bodyTemplate = bodyTpl,
                                    priorityTemplate = priorityTpl,
                                    urlTemplate = urlTpl,
                                    copyTemplate = copyTpl,
                                    copyRegex = copyRegex
                                )
                            )
                            onDismissCreateDialog()
                        }
                    }
                ) {
                    Text("保存", color = ios.blue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCreateDialog) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }

    confirmDeleteTpl?.let { tpl ->
        AlertDialog(
            onDismissRequest = { confirmDeleteTpl = null },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text("删除模板「${tpl.name}」？", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ios.label)
            },
            text = {
                Text(
                    "删除后不可恢复，已绑定该模板的通道将自动回退为默认解析规则。",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = ios.secondaryLabel
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTemplate(tpl.id)
                        confirmDeleteTpl = null
                    }
                ) {
                    Text("确认删除", color = ios.red, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteTpl = null }) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }
}
