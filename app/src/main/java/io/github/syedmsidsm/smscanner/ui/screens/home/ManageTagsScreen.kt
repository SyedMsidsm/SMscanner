package io.github.syedmsidsm.smscanner.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.db.TagWithCount
import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import kotlinx.coroutines.launch

/**
 * Manage tags screen (07 Everyday board 6, SPEC Block 7 step 3).
 */
@Composable
fun ManageTagsScreen(
    documentRepository: DocumentRepository,
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()
    val tags by documentRepository.observeTagsWithCounts().collectAsState(initial = emptyList())

    var menuTag by remember { mutableStateOf<TagWithCount?>(null) }
    var renameTarget by remember { mutableStateOf<TagWithCount?>(null) }
    var deleteTarget by remember { mutableStateOf<TagWithCount?>(null) }
    var showNewTagDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 56 dp Holo action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(c.actionBar)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(role = Role.Button, onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = "←",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = c.textStrong),
                    )
                }
                BasicText(
                    text = stringResource(R.string.tags_manage_title),
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Light,
                        fontSize = 20.sp,
                        color = c.textStrong,
                    ),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(tags, key = { it.id }) { tag ->
                    val countStr = if (tag.docCount == 1) {
                        stringResource(R.string.tags_doc_count_one)
                    } else {
                        stringResource(R.string.tags_doc_count_many, tag.docCount)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = tag.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 16.sp,
                                    color = c.textStrong,
                                ),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            BasicText(
                                text = countStr,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 12.5.sp,
                                    color = c.secondaryText,
                                ),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clickable(role = Role.Button) { menuTag = tag },
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = "⋮",
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = c.text,
                                ),
                            )
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF222222)))
                }
            }

            // Bottom NEW TAG bar
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .background(c.actionBar)
                    .clickable(role = Role.Button) { showNewTagDialog = true },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "+ " + stringResource(R.string.tags_new_tag_btn),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = 0.8.sp,
                        color = c.accent,
                    ),
                )
            }
        }

        // Tag ⋮ popup menu
        val activeMenu = menuTag
        if (activeMenu != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable { menuTag = null },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .width(220.dp)
                        .background(Color(0xFF222222))
                        .border(1.dp, Color(0xFF3E3E3E)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                menuTag = null
                                renameTarget = activeMenu
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        BasicText(
                            text = stringResource(R.string.home_menu_rename),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = Color.White),
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF343434)))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                menuTag = null
                                deleteTarget = activeMenu
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        BasicText(
                            text = stringResource(R.string.tags_delete_btn),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = Color(0xFFFF6B6B)),
                        )
                    }
                }
            }
        }

        // New tag dialog
        if (showNewTagDialog) {
            var draft by remember { mutableStateOf("") }
            HoloDialog(
                title = stringResource(R.string.tags_new_tag_btn),
                onDismissRequest = { showNewTagDialog = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { showNewTagDialog = false },
                positiveText = stringResource(R.string.tags_add_btn),
                onPositive = {
                    val clean = draft.trim()
                    if (clean.isNotEmpty()) {
                        scope.launch { documentRepository.createTag(clean) }
                        showNewTagDialog = false
                    }
                },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp)) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 60) draft = it },
                        singleLine = true,
                        cursorBrush = SolidColor(c.accent),
                        textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent))
                }
            }
        }

        // Rename tag dialog
        val rTag = renameTarget
        if (rTag != null) {
            var draft by remember(rTag.id) { mutableStateOf(rTag.name) }
            HoloDialog(
                title = stringResource(R.string.tags_rename_title),
                onDismissRequest = { renameTarget = null },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { renameTarget = null },
                positiveText = stringResource(R.string.review_save_btn),
                onPositive = {
                    val clean = draft.trim()
                    if (clean.isNotEmpty()) {
                        scope.launch { documentRepository.renameTag(rTag.id, clean) }
                        renameTarget = null
                    }
                },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp)) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 60) draft = it },
                        singleLine = true,
                        cursorBrush = SolidColor(c.accent),
                        textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent))
                }
            }
        }

        // Delete tag confirm dialog
        val dTag = deleteTarget
        if (dTag != null) {
            HoloDialog(
                title = stringResource(R.string.tags_delete_title),
                onDismissRequest = { deleteTarget = null },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { deleteTarget = null },
                positiveText = stringResource(R.string.tags_delete_btn),
                onPositive = {
                    scope.launch { documentRepository.deleteTag(dTag.id) }
                    deleteTarget = null
                },
            ) {
                BasicText(
                    text = stringResource(R.string.tags_delete_body, dTag.name, dTag.docCount),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 22.sp, color = c.text),
                )
            }
        }
    }
}
