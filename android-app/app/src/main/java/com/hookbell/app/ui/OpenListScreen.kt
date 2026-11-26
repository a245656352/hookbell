package com.hookbell.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.data.OpenListFsItem
import com.hookbell.app.ui.theme.IosBlueLight
import com.hookbell.app.ui.theme.IosColors
import com.hookbell.app.ui.theme.IosGray
import com.hookbell.app.ui.theme.IosGreenLight
import com.hookbell.app.ui.theme.IosOrangeLight
import com.hookbell.app.ui.theme.IosPink
import com.hookbell.app.ui.theme.IosPurple

@Composable
fun OpenListScreen(
    uiState: HookBellUiState,
    showCreateFolderDialog: Boolean,
    onDismissCreateFolder: () -> Unit,
    onLoadPath: (String, Boolean) -> Unit,
    onNavigateUp: () -> Unit,
    onSelectFile: (OpenListFsItem) -> Unit,
    onDismissFileDialog: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onGoSettings: () -> Unit
) {
    val ios = IosColors
    val context = LocalContext.current
    val baseUrl = uiState.config.openListUrl.trim().trimEnd('/')
    var showWebDavInfo by remember { mutableStateOf(false) }

    BackHandler(enabled = uiState.openListPath != "/") {
        onNavigateUp()
    }

    LaunchedEffect(baseUrl) {
        if (baseUrl.isNotBlank() && uiState.openListItems.isEmpty() && !uiState.openListLoading) {
            onLoadPath(uiState.openListPath, false)
        }
    }

    if (baseUrl.isBlank()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            IosGroupedCard(cornerRadius = 16.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("☁️", fontSize = 36.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("尚未配置 OpenList 网盘", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ios.label)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "请先连接中继服务器自动同步，或在「设置 → 扩展服务」填入 OpenList 地址与账号。",
                        fontSize = 13.5.sp,
                        color = ios.secondaryLabel,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    IosPrimaryButton(
                        text = "前往设置",
                        onClick = onGoSettings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        return
    }

    val currentPath = uiState.openListPath.ifBlank { "/" }
    val items = uiState.openListItems

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ios.groupedBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Path & WebDAV quick bar
        item(key = "openlist_header") {
            IosGroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (currentPath != "/") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable(onClick = onNavigateUp)
                                .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "返回上级",
                                tint = ios.blue,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("上一级", color = ios.blue, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    } else {
                        Text("根目录", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = ios.label)
                    }

                    Text(
                        text = currentPath,
                        fontSize = 13.sp,
                        color = ios.secondaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        textAlign = TextAlign.End
                    )
                }

                IosHairlineDivider(startPadding = 14.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clickable { showWebDavInfo = true },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Link, null, tint = ios.blue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("WebDAV 信息", color = ios.blue, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .height(22.dp)
                            .background(ios.separator)
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clickable { openExternalUrl(context, baseUrl) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.OpenInBrowser, null, tint = ios.blue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("打开网页版", color = ios.blue, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        if (uiState.openListError != null) {
            item(key = "openlist_err") {
                IosGroupedCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = uiState.openListError,
                            color = ios.red,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        IosSecondaryButton(
                            text = "重试",
                            onClick = { onLoadPath(currentPath, true) },
                            modifier = Modifier.width(120.dp)
                        )
                    }
                }
            }
        } else if (uiState.openListLoading && items.isEmpty()) {
            item(key = "openlist_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("正在读取云盘目录...", color = ios.secondaryLabel, fontSize = 14.sp)
                }
            }
        } else if (items.isEmpty()) {
            item(key = "openlist_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("当前文件夹为空", color = ios.secondaryLabel, fontSize = 14.5.sp)
                }
            }
        } else {
            item(key = "openlist_files") {
                IosGroupedCard {
                    items.forEachIndexed { idx, item ->
                        OpenListItemRow(
                            item = item,
                            onClick = {
                                if (item.isDir) {
                                    val next = if (currentPath == "/") "/${item.name}" else "$currentPath/${item.name}"
                                    onLoadPath(next, false)
                                } else {
                                    onSelectFile(item)
                                }
                            }
                        )
                        if (idx < items.lastIndex) {
                            IosHairlineDivider(startPadding = 60.dp)
                        }
                    }
                }
            }
        }
    }

    // Selected file actions dialog (Play / Copy Direct Link / Copy WebDAV URL)
    uiState.selectedOpenListFile?.let { file ->
        val webDavUrl = buildString {
            append(baseUrl)
            append("/dav")
            val fullPath = if (currentPath == "/") "/${file.name}" else "$currentPath/${file.name}"
            append(fullPath)
        }
        AlertDialog(
            onDismissRequest = onDismissFileDialog,
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = file.name,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ios.label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = buildString {
                            append("大小：${formatBytes(file.size)}")
                            if (file.provider.isNotBlank()) append(" · ${file.provider}")
                        },
                        fontSize = 13.sp,
                        color = ios.secondaryLabel
                    )
                    if (file.rawUrl.isNotBlank()) {
                        IosPrimaryButton(
                            text = "播放 / 打开文件",
                            icon = Icons.Default.PlayCircle,
                            onClick = {
                                openMediaUrl(context, file.rawUrl, file.name)
                                onDismissFileDialog()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        IosSecondaryButton(
                            text = "复制直链地址",
                            icon = Icons.Default.ContentCopy,
                            onClick = {
                                copyToClipboard(context, file.rawUrl, "文件直链已复制")
                                onDismissFileDialog()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    IosSecondaryButton(
                        text = "复制 WebDAV 路径",
                        icon = Icons.Default.Link,
                        onClick = {
                            copyToClipboard(context, webDavUrl, "WebDAV 路径已复制")
                            onDismissFileDialog()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissFileDialog) {
                    Text("关闭", color = ios.blue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // WebDAV info dialog
    if (showWebDavInfo) {
        val davUrl = "$baseUrl/dav/"
        AlertDialog(
            onDismissRequest = { showWebDavInfo = false },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = { Text("WebDAV 连接信息", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ios.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ios.groupedBackground)
                            .padding(11.dp)
                    ) {
                        Text(
                            text = buildString {
                                appendLine("地址: $davUrl")
                                if (uiState.config.openListUsername.isNotBlank()) {
                                    appendLine("账号: ${uiState.config.openListUsername}")
                                }
                                if (uiState.config.openListPassword.isNotBlank()) {
                                    append("密码: ${uiState.config.openListPassword}")
                                }
                            }.trim(),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = ios.label
                        )
                    }
                    IosPrimaryButton(
                        text = "复制 WebDAV 地址",
                        icon = Icons.Default.ContentCopy,
                        onClick = {
                            copyToClipboard(context, davUrl, "WebDAV 地址已复制")
                            showWebDavInfo = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showWebDavInfo = false }) {
                    Text("完成", color = ios.blue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Create Folder Dialog
    if (showCreateFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismissCreateFolder,
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = { Text("新建文件夹", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ios.label) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ios.groupedBackground)
                ) {
                    IosLabeledInputRow(
                        label = "名称",
                        value = folderName,
                        onValueChange = { folderName = it },
                        placeholder = "输入新文件夹名称",
                        labelWidth = 52.dp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (folderName.isNotBlank()) {
                            onCreateFolder(folderName.trim())
                            onDismissCreateFolder()
                        }
                    }
                ) {
                    Text("创建", color = ios.blue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCreateFolder) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }
}

@Composable
private fun OpenListItemRow(
    item: OpenListFsItem,
    onClick: () -> Unit
) {
    val ios = IosColors
    val (icon, color) = resolveFileIconAndColor(item)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosIconTile(icon = icon, backgroundColor = color, size = 34.dp, iconSize = 19.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                fontSize = 15.5.sp,
                fontWeight = if (item.isDir) FontWeight.SemiBold else FontWeight.Normal,
                color = ios.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = buildString {
                if (!item.isDir) append(formatBytes(item.size))
                val datePart = item.modified.take(16).replace("T", " ")
                if (datePart.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(datePart)
                }
            }
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(text = sub, fontSize = 12.sp, color = ios.secondaryLabel)
            }
        }
        if (item.isDir) {
            IosChevron()
        }
    }
}

private fun resolveFileIconAndColor(item: OpenListFsItem): Pair<ImageVector, Color> {
    if (item.isDir) return Icons.Default.Folder to IosBlueLight
    val ext = item.name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "mp4", "mkv", "mov", "avi", "ts", "flv", "webm", "m4v", "rmvb" -> Icons.Default.PlayCircle to IosPurple
        "mp3", "flac", "wav", "m4a", "aac", "ogg" -> Icons.Default.MusicNote to IosPink
        "jpg", "jpeg", "png", "webp", "gif", "heic", "bmp" -> Icons.Default.Image to IosGreenLight
        "zip", "rar", "7z", "tar", "gz", "apk" -> Icons.Default.FolderZip to IosOrangeLight
        else -> Icons.Default.Description to IosGray
    }
}

private fun openMediaUrl(context: Context, url: String, fileName: String) {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    val mime = when (ext) {
        "mp4", "mkv", "mov", "avi", "ts", "flv", "webm", "m4v" -> "video/*"
        "mp3", "flac", "wav", "m4a", "aac", "ogg" -> "audio/*"
        "jpg", "jpeg", "png", "webp", "gif" -> "image/*"
        else -> "*/*"
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(url), mime)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            openExternalUrl(context, url)
        } catch (_: Exception) {
            Toast.makeText(context, "未找到可打开该文件的应用", Toast.LENGTH_SHORT).show()
        }
    }
}
