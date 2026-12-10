/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.channel

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.nec.muable.R
import moe.nec.muable.service.IChatMessage
import moe.nec.muable.ui.components.HarmonyCard
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.components.HarmonyIconButton
import moe.nec.muable.ui.components.HarmonyPrimaryButton
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.viewmodel.ChatTarget
import moe.nec.muable.util.BitmapUtils
import moe.nec.muable.util.HtmlSegment
import moe.nec.muable.util.HtmlUtils
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun ChannelChatPane(
    messages: List<IChatMessage>,
    selfSessionId: Int,
    currentChannelName: String,
    chatTarget: ChatTarget?,
    loadExternalImages: Boolean,
    maxImageMessageLength: Int,
    onClearChatTarget: () -> Unit,
    onClearChat: () -> Unit,
    onSendText: (String) -> Unit,
    onSendHtml: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var draft by remember { mutableStateOf("") }
    var pendingBitmapPreview by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                decodeOrientedResizedBitmap(context, uri)
            }
            if (decoded != null) {
                pendingBitmapPreview = decoded
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            imagePickerLauncher.launch("image/*")
        } else {
            Toast.makeText(context, R.string.grant_perm_storage, Toast.LENGTH_LONG).show()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Target & clear bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(HarmonyTheme.shapes.capsule)
                    .background(if (chatTarget != null) colors.brandContainer else colors.compBackgroundPrimary)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AlternateEmail,
                    contentDescription = null,
                    tint = if (chatTarget != null) colors.brand else colors.fontSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (chatTarget != null) {
                        "${stringResource(R.string.current_chat_target)}: ${chatTarget.displayName}"
                    } else {
                        currentChannelName.ifEmpty { stringResource(R.string.channel) }
                    },
                    style = typography.captionLarge,
                    color = if (chatTarget != null) colors.brand else colors.fontSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (chatTarget != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = colors.brand,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(onClick = onClearChatTarget),
                    )
                }
            }

            if (messages.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                HarmonyIconButton(
                    icon = Icons.Rounded.DeleteSweep,
                    contentDescription = stringResource(R.string.clearChat),
                    onClick = onClearChat,
                )
            }
        }

        HarmonyCard(modifier = Modifier.weight(1f)) {
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.empty_chat_hint),
                        style = typography.bodyMedium,
                        color = colors.fontTertiary,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(messages, key = { index, _ -> index }) { _, message ->
                        Box(modifier = Modifier.animateItem()) {
                            ChatMessageItem(
                                message = message,
                                selfSessionId = selfSessionId,
                                loadExternalImages = loadExternalImages,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Composer bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = HarmonyTheme.shapes.xl,
            color = colors.compBackgroundPrimary,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HarmonyIconButton(
                    icon = Icons.Rounded.Image,
                    contentDescription = null,
                    onClick = {
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) !=
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                        } else {
                            imagePickerLauncher.launch("image/*")
                        }
                    },
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (draft.isEmpty()) {
                        val hint = if (chatTarget != null) {
                            if (chatTarget.userSession != null) {
                                stringResource(R.string.messageToUser, chatTarget.displayName)
                            } else {
                                stringResource(R.string.messageToChannel, chatTarget.displayName)
                            }
                        } else {
                            stringResource(R.string.messageToChannel, currentChannelName)
                        }
                        Text(
                            text = hint,
                            style = typography.bodyMedium,
                            color = colors.fontTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        maxLines = 4,
                        textStyle = typography.bodyMedium.copy(color = colors.fontPrimary),
                        cursorBrush = SolidColor(colors.brand),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (draft.isNotBlank()) {
                                    onSendText(draft)
                                    draft = ""
                                }
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                HarmonyIconButton(
                    icon = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.send_message),
                    enabled = draft.isNotBlank(),
                    containerColor = if (draft.isNotBlank()) colors.brand else colors.compBackgroundSecondary,
                    tint = if (draft.isNotBlank()) colors.onBrand else colors.fontTertiary,
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSendText(draft)
                            draft = ""
                        }
                    },
                )
            }
        }
    }

    pendingBitmapPreview?.let { bmp ->
        HarmonyDialog(
            title = stringResource(R.string.image_confirm_send),
            onDismiss = { pendingBitmapPreview = null },
            buttons = {
                HarmonySecondaryButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = { pendingBitmapPreview = null },
                    modifier = Modifier.weight(1f),
                )
                HarmonyPrimaryButton(
                    text = stringResource(R.string.send_message),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val bitmapToSend = bmp
                        pendingBitmapPreview = null
                        scope.launch {
                            val html = withContext(Dispatchers.IO) {
                                compressBitmapToMumbleHtml(bitmapToSend, maxImageMessageLength)
                            }
                            if (html != null) {
                                onSendHtml(html)
                            }
                        }
                    },
                )
            },
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .clip(HarmonyTheme.shapes.md),
            )
        }
    }
}

@Composable
private fun ChatMessageItem(
    message: IChatMessage,
    selfSessionId: Int,
    loadExternalImages: Boolean,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val timeFormat = remember { SimpleDateFormat.getTimeInstance() }
    val timeText = remember(message.receivedTime) { timeFormat.format(Date(message.receivedTime)) }

    when (message) {
        is IChatMessage.InfoMessage -> {
            val bg = when (message.type) {
                IChatMessage.InfoMessage.Type.WARNING -> colors.warningContainer
                IChatMessage.InfoMessage.Type.ERROR -> colors.alertContainer
                IChatMessage.InfoMessage.Type.INFO -> colors.compBackgroundSecondary
            }
            val fg = when (message.type) {
                IChatMessage.InfoMessage.Type.WARNING -> colors.warning
                IChatMessage.InfoMessage.Type.ERROR -> colors.alert
                IChatMessage.InfoMessage.Type.INFO -> colors.fontSecondary
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .clip(HarmonyTheme.shapes.lg)
                        .background(bg)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RichHtmlBody(
                        html = message.body,
                        textColor = fg,
                        linkColor = colors.brand,
                        loadExternalImages = loadExternalImages,
                    )
                    Text(
                        text = timeText,
                        style = typography.captionMedium,
                        color = colors.fontTertiary,
                    )
                }
            }
        }

        is IChatMessage.TextMessage -> {
            val msg = message.message
            val isSelf = msg.actor == selfSessionId
            val targetChannel = msg.targetChannels?.firstOrNull()
            val targetTree = msg.targetTrees?.firstOrNull()
            val targetUser = msg.targetUsers?.firstOrNull()
            val header = when {
                targetChannel?.name != null ->
                    stringResource(R.string.chat_message_to, msg.actorName, targetChannel.name)
                targetTree?.name != null ->
                    stringResource(R.string.chat_message_to, msg.actorName, targetTree.name)
                targetUser?.name != null ->
                    stringResource(R.string.chat_message_to, msg.actorName, targetUser.name)
                else -> msg.actorName ?: stringResource(R.string.unknown)
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = if (isSelf) Alignment.End else Alignment.Start,
            ) {
                Text(
                    text = "$header • $timeText",
                    style = typography.captionMedium,
                    color = colors.fontTertiary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Box(
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .clip(
                            RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = if (isSelf) 16.dp else 4.dp,
                                bottomEnd = if (isSelf) 4.dp else 16.dp,
                            ),
                        )
                        .background(if (isSelf) colors.brand else colors.compBackgroundSecondary)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    RichHtmlBody(
                        html = message.body,
                        textColor = if (isSelf) colors.onBrand else colors.fontPrimary,
                        linkColor = if (isSelf) colors.onBrand else colors.brand,
                        loadExternalImages = loadExternalImages,
                    )
                }
            }
        }
    }
}

@Composable
private fun RichHtmlBody(
    html: String,
    textColor: androidx.compose.ui.graphics.Color,
    linkColor: androidx.compose.ui.graphics.Color,
    loadExternalImages: Boolean,
) {
    val uriHandler = LocalUriHandler.current
    val segments = remember(html) { HtmlUtils.parseRichSegments(html) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        segments.forEach { seg ->
            when (seg) {
                is HtmlSegment.TextBlock -> {
                    val annotated = remember(seg, linkColor) {
                        buildAnnotatedString {
                            append(seg.text)
                            seg.links.forEach { span ->
                                addStyle(
                                    style = SpanStyle(
                                        color = linkColor,
                                        textDecoration = TextDecoration.Underline,
                                    ),
                                    start = span.start,
                                    end = span.end,
                                )
                                addLink(
                                    LinkAnnotation.Url(
                                        url = span.url,
                                        styles = TextLinkStyles(
                                            style = SpanStyle(
                                                color = linkColor,
                                                textDecoration = TextDecoration.Underline,
                                            ),
                                        ),
                                        linkInteractionListener = {
                                            runCatching { uriHandler.openUri(span.url) }
                                        },
                                    ),
                                    start = span.start,
                                    end = span.end,
                                )
                            }
                        }
                    }
                    Text(
                        text = annotated,
                        style = HarmonyTheme.typography.bodyMedium,
                        color = textColor,
                    )
                }
                is HtmlSegment.ImageBlock -> {
                    if (seg.src.startsWith("data:image", ignoreCase = true) ||
                        seg.src.startsWith("data%3Aimage", ignoreCase = true)
                    ) {
                        val bmp = remember(seg.src) { HtmlUtils.decodeBase64Image(seg.src) }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .clip(HarmonyTheme.shapes.sm),
                            )
                        }
                    } else if (loadExternalImages) {
                        AsyncImage(
                            model = seg.src,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .clip(HarmonyTheme.shapes.sm),
                        )
                    }
                }
            }
        }
    }
}

private fun decodeOrientedResizedBitmap(context: android.content.Context, uri: Uri): Bitmap? {
    var flipped = false
    var rotationDeg = 0
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            flipped = exif.isFlipped
            rotationDeg = exif.rotationDegrees
        }
    }
    val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream)
    } ?: return null

    val oriented = if (flipped || rotationDeg > 0) {
        val matrix = Matrix().apply {
            if (flipped) postScale(-1f, 1f, bitmap.width / 2f, bitmap.height / 2f)
            if (rotationDeg > 0) postRotate(rotationDeg.toFloat())
        }
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, false)
    } else {
        bitmap
    }
    return BitmapUtils.resizeKeepingAspect(oriented, 600, 400)
}

private fun compressBitmapToMumbleHtml(resized: Bitmap, maxSize: Int): String? {
    var quality = 97
    var compressed: ByteArray? = null
    while (quality > 0) {
        val stream = ByteArrayOutputStream()
        if (resized.compress(Bitmap.CompressFormat.JPEG, quality, stream)) {
            val candidate = stream.toByteArray()
            if (maxSize == 0 || 4 * (candidate.size / 3) + 4 < maxSize) {
                compressed = candidate
                break
            }
        }
        quality -= 10
    }
    val bytes = compressed ?: return null
    val imageStr = Base64.encodeToString(bytes, Base64.NO_WRAP)
    val encoded = URLEncoder.encode(imageStr, "UTF-8")
    return "<img src=\"data:image/jpeg;base64,$encoded\"/>"
}
