package io.github.chhsiching.glmquotanotify.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme

/**
 * The account page of ticket #4 (`open=account&acc=new` / `acc=invalid` in
 * the prototype map): the page head with the back arrow and 添加账号, the
 * form card with the name and the key (its paste action), the rule of the
 * key, the verification's note and the full-width action. The paste action
 * verifies the key with one quota request, as the prototype's does: the plan
 * line opens the 添加 action, `Key 无效` or `该账号没有 Coding Plan` keep it
 * shut; 添加 then stores the account and shows the monitor.
 */
@Composable
fun AccountPage(model: AppModel) {
    BackHandler { model.closeAccountPage() }
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * textScale
    Column(Modifier.fillMaxSize()) {
        PageHead(title = if (model.form.editing == null) "添加账号" else "账号", onBack = model::closeAccountPage,
            titleStart = if (model.form.editing == null) 8.dp else 16.dp,
            titleOverlap = if (model.form.editing == null) 0.dp else (-16 * spacing).dp)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
                    .border(1.dp, colors.cardEdge, RoundedCornerShape(12.dp))
                    .padding(16.dp),
            ) {
                FormField(
                    label = "名称",
                    value = model.form.name,
                    onValueChange = model::editName,
                    placeholder = "账号名称",
                    description = "名称",
                )
                if ((model.form.verified || model.form.editing != null) && model.form.name.isBlank()) {
                    // the prototype's accNameNote: the key checked out, the name is what is missing
                    Text(
                        "未填写名称",
                        style = type.body,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                if (model.form.editing == null || model.form.replacingKey) {
                    FormField(
                        label = "API key",
                        value = model.form.key,
                        onValueChange = model::editKey,
                        placeholder = "API key",
                        description = "API key",
                        password = true,
                        modifier = Modifier.padding(top = 16.dp),
                        trailing = { PasteButton(onPaste = model::pasteKey) },
                    )
                } else {
                    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("API key", style = type.body, color = colors.textSecondary)
                        Text(maskedKey(model.form.editing!!.key), style = type.body, color = colors.textPrimary,
                            modifier = Modifier.weight(1f).padding(start = 8.dp))
                        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(colors.fill)
                            .clickable(role = Role.Button, onClick = model::replaceKey).padding(horizontal = 10.dp, vertical = 5.dp)) {
                            Text("更换", style = type.body, color = colors.textPrimary)
                        }
                    }
                }
            }
            Text(
                "key 仅保存在本机，仅发送至智谱官方接口",
                style = type.body,
                color = colors.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.fill)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
            model.form.note?.let { note ->
                val (text, warn) = when (note) {
                    is AppModel.FormNote.Warn -> note.text to true
                    is AppModel.FormNote.Plain -> note.text to false
                }
                Text(
                    text,
                    style = type.body,
                    color = if (warn) colors.dangerText else colors.textSecondary,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            if (model.form.editing != null) {
                Box(Modifier.fillMaxWidth().padding(top = 24.dp).heightIn(min = (44 * spacing).dp)
                    .clickable(role = Role.Button, onClick = model::askToRemoveAccount),
                    contentAlignment = Alignment.Center) {
                    Text("移除账号", style = type.bodyRelaxed, color = colors.dangerText)
                }
            }
            PrimaryButton(
                if (model.form.editing == null) "添加" else "保存",
                onClick = model::submitAccount,
                enabled = model.form.canSubmit,
                modifier = if (model.form.editing == null) Modifier.padding(top = 24.dp) else Modifier,
            )
        }
    }
    if (model.confirmingAccountRemoval) {
        Dialog(onDismissRequest = model::cancelAccountRemoval, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            val screenHeight = LocalConfiguration.current.screenHeightDp
            val maxHeight = (screenHeight * 0.9f).dp
            val shift = with(LocalDensity.current) { (screenHeight * 0.05f).dp.roundToPx() }
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                window?.let {
                    val attributes = it.attributes
                    if (attributes.y != -shift) {
                        attributes.y = -shift
                        it.attributes = attributes
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(max = maxHeight)
                .clip(RoundedCornerShape(16.dp)).background(colors.sheet)
                .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState()).padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(GqnIcons.Triangle, contentDescription = null, tint = colors.warning,
                        modifier = Modifier.size((20 * textScale).dp))
                    Text("移除 ${model.form.editing?.name.orEmpty()}？", style = type.heading.copy(fontWeight = FontWeight(600)), color = colors.textPrimary)
                }
                Text("不再监控该账号\n移除后无法恢复", Modifier.padding(top = 16.dp),
                    style = type.bodyLoose, color = colors.textSecondary)
                RemovalAction("移除", destructive = true, onClick = model::confirmAccountRemoval,
                    modifier = Modifier.padding(top = 20.dp))
                RemovalAction("取消", destructive = false, onClick = model::cancelAccountRemoval,
                    modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun RemovalAction(label: String, destructive: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Box(modifier.fillMaxWidth().heightIn(min = (44 * spacing).dp).clip(RoundedCornerShape(8.dp))
        .background(if (destructive) colors.danger else colors.buttonSecondary)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center) {
        Text(label, style = GqnTheme.type.bodyRelaxed, color = if (destructive) colors.onDanger else colors.textPrimary)
    }
}

/**
 * One field of the form card: the label above, the 40 dp input line, its
 * placeholder, the focus hairline, and an optional control at the trailing
 * edge (the key's paste).
 */
@Composable
private fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    description: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, style = type.body.copy(fontWeight = FontWeight(500)), color = colors.textSoft)
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.card)
                .border(1.dp, if (focused) colors.lineFocus else colors.line, RoundedCornerShape(8.dp)),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = type.body.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.textPrimary),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = if (password) {
                    KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)
                } else {
                    KeyboardOptions.Default
                },
                modifier = Modifier
                    .fillMaxSize()
                    .onFocusChanged { focused = it.isFocused }
                    .padding(start = 12.dp, end = if (trailing != null) (64 * textScale).dp else 12.dp)
                    .semantics(mergeDescendants = true) { contentDescription = description },
                decorationBox = { innerTextField ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text(placeholder, style = type.body, color = colors.textTertiary)
                        innerTextField()
                    }
                },
            )
            if (trailing != null) {
                Box(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)) { trailing() }
            }
        }
    }
}

/** `粘贴`: the clipboard's text into the key field, as a phone's paste does. */
@Composable
private fun PasteButton(onPaste: (String?) -> Unit) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    val context = LocalContext.current
    Box(
        Modifier
            .heightIn(min = (28 * spacing).dp)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.fill)
            .clickable(role = Role.Button) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                onPaste(text?.trim())
            }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("粘贴", style = type.body, color = colors.textPrimary)
    }
}
