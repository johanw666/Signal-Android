/*
 * Copyright 2026 Signal Messenger, LLC
 * SPDX-License-Identifier: AGPL-3.0-only
 */

package org.signal.appsettings.chats

import androidx.annotation.VisibleForTesting
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch
import org.signal.appsettings.AppSettingsLazyColumn
import org.signal.appsettings.R
import org.signal.appsettings.backups.BackupCreationProgress
import org.signal.appsettings.backups.BackupCreationProgressRow
import org.signal.core.ui.biometrics.rememberBiometricsAuthentication
import org.signal.core.ui.compose.DayNightPreviews
import org.signal.core.ui.compose.Dividers
import org.signal.core.ui.compose.Rows
import org.signal.core.ui.compose.Scaffolds
import org.signal.core.ui.compose.SignalIcons
import org.signal.core.ui.compose.SignalPreviewWrapper
import org.signal.core.ui.compose.Snackbars
import org.signal.core.ui.compose.Texts
// JW: added
import android.app.Activity
import android.os.Build
import android.content.Intent
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource

@VisibleForTesting
object ChatsSettingsTestTags {
  const val SCROLLER = "scroller"
  const val ROW_GENERATE_LINK_PREVIEWS = "row-generate-link-previews"
  const val ROW_AUTOPLAY_STICKERS_AND_GIFS = "row-autoplay-stickers-and-gifs"
  const val ROW_USE_ADDRESS_BOOK = "row-use-address-book"
  const val ROW_KEEP_MUTED_CHATS_ARCHIVED = "row-keep-muted-chats-archived"
  const val ROW_CHAT_FOLDERS = "row-chat-folders"
  const val ROW_EXPORT_CHAT_HISTORY = "row-export-chat-history"
  const val ROW_EXPORT_PROGRESS = "row-export-progress"
  const val ROW_USE_SYSTEM_EMOJI = "row-use-system-emoji"
  const val ROW_ENTER_KEY_SENDS = "row-enter-key-sends"
  const val DIALOG_CHOOSE_A_FOLDER = "dialog-choose-a-folder"
  const val DIALOG_EXPORT_COMPLETE = "dialog-export-complete"
}

@Composable
fun ChatsSettingsScreen(
  state: ChatsSettingsState,
  onEvent: (ChatsSettingsEvents) -> Unit
) {
  LifecycleResumeEffect(Unit) {
    onEvent(ChatsSettingsEvents.Refresh)
    onPauseOrDispose {}
  }

  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val authenticationFailedMessage = stringResource(R.string.ChatsSettingsFragment__authentication_failed)
  val exportBiometrics = rememberBiometricsAuthentication(
    promptTitle = stringResource(R.string.ChatsSettingsFragment__unlock_to_export_chat_history),
    onAuthenticationFailed = {
      coroutineScope.launch {
        snackbarHostState.showSnackbar(authenticationFailedMessage)
      }
    }
  )
  // JW: added, implementation thanks to Ocedinsal (https://github.com/ocedinsal)
  val context = LocalContext.current
  val backupDirLauncher =
    rememberLauncherForActivityResult(
      object : ActivityResultContract<Unit, Uri?>() {
        override fun createIntent(
          context: Context,
          input: Unit
        ) = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
          addFlags(
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_READ_URI_PERMISSION
          )
          val current = state.chatBackupsLocationUri
          if (current != null && Build.VERSION.SDK_INT >= 26) {
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(current))
          }
        }

        override fun parseResult(
          resultCode: Int,
          intent: Intent?
        ) = if (resultCode == Activity.RESULT_OK)
          intent?.data else null
      }
    ) { uri ->
      uri?.let {
        val name = try {
          DocumentFile.fromTreeUri(context, it)?.name ?: ""
        } catch (_: Exception) { "" }
        try {
          context.contentResolver.takePersistableUriPermission(
            it,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
          )
        } catch (_: SecurityException) {}
        onEvent(
          ChatsSettingsEvents.BackupDirectoryChanged(it, name)
        )
      }
    }

  Scaffolds.Settings(
    title = stringResource(R.string.preferences_chats__chats),
    onNavigationClick = { onEvent(ChatsSettingsEvents.NavigateBackClicked) },
    navigationIcon = SignalIcons.ArrowStart.imageVector,
    navigationContentDescription = stringResource(R.string.ChatsSettingsScreen__go_back),
    snackbarHost = {
      Snackbars.Host(snackbarHostState)
    },
    expandableTitle = true
  ) { paddingValues ->
    AppSettingsLazyColumn(
      scaffoldPadding = paddingValues,
      modifier = Modifier.testTag(ChatsSettingsTestTags.SCROLLER)
    ) {
      item {
        Rows.ToggleRow(
          modifier = Modifier.testTag(ChatsSettingsTestTags.ROW_GENERATE_LINK_PREVIEWS),
          text = stringResource(R.string.preferences__generate_link_previews),
          label = stringResource(R.string.preferences__retrieve_link_previews_from_websites_for_messages),
          enabled = state.isRegisteredAndUpToDate(),
          checked = state.generateLinkPreviews,
          onCheckChanged = { onEvent(ChatsSettingsEvents.GenerateLinkPreviewsChanged(it)) }
        )
      }

      // JW: added
      item {
        Rows.ToggleRow(
          text = stringResource(R.string.preferences_chats__send_link_preview_images),
          label = stringResource(R.string.preferences_chats__send_link_preview_images_summary),
          enabled = state.isRegisteredAndUpToDate(),
          checked = state.generateLinkPreviewImages,
          onCheckChanged = { onEvent(ChatsSettingsEvents.SetGenerateLinkPreviewImages(it)) }
        )
      }

      item {
        Rows.ToggleRow(
          modifier = Modifier.testTag(ChatsSettingsTestTags.ROW_AUTOPLAY_STICKERS_AND_GIFS),
          text = stringResource(R.string.ChatsSettingsFragment__autoplay_stickers_and_gifs),
          label = stringResource(R.string.ChatsSettingsFragment__when_turned_on_stickers_and_gifs_will_play_automatically),
          enabled = state.isRegisteredAndUpToDate(),
          checked = state.shouldAutoplayStickersAndGifs,
          onCheckChanged = { onEvent(ChatsSettingsEvents.AutoplayStickersAndGifsChanged(it)) }
        )
      }

      item {
        Rows.ToggleRow(
          modifier = Modifier.testTag(ChatsSettingsTestTags.ROW_USE_ADDRESS_BOOK),
          text = stringResource(R.string.preferences__pref_use_address_book_photos),
          label = stringResource(R.string.preferences__display_contact_photos_from_your_address_book_if_available),
          enabled = state.isRegisteredAndUpToDate(),
          checked = state.useAddressBook,
          onCheckChanged = { onEvent(ChatsSettingsEvents.UseAddressBookChanged(it)) }
        )
      }

      item {
        Rows.ToggleRow(
          modifier = Modifier.testTag(ChatsSettingsTestTags.ROW_KEEP_MUTED_CHATS_ARCHIVED),
          text = stringResource(R.string.preferences__pref_keep_muted_chats_archived),
          label = stringResource(R.string.preferences__muted_chats_that_are_archived_will_remain_archived),
          enabled = state.isRegisteredAndUpToDate(),
          checked = state.keepMutedChatsArchived,
          onCheckChanged = { onEvent(ChatsSettingsEvents.KeepMutedChatsArchivedChanged(it)) }
        )
      }

      item {
        Dividers.Default()
      }

      item {
        Texts.SectionHeader(stringResource(R.string.ChatsSettingsFragment__chat_folders))
      }

      if (state.folderCount == 1) {
        item {
          Rows.TextRow(
            modifier = Modifier.testTag(ChatsSettingsTestTags.ROW_CHAT_FOLDERS),
            text = stringResource(R.string.ChatsSettingsFragment__add_chat_folder),
            enabled = state.isRegisteredAndUpToDate(),
            onClick = { onEvent(ChatsSettingsEvents.ChatFoldersClicked) }
          )
        }
      } else {
        item {
          Rows.TextRow(
            modifier = Modifier.testTag(ChatsSettingsTestTags.ROW_CHAT_FOLDERS),
            text = stringResource(R.string.ChatsSettingsFragment__add_edit_chat_folder),
            label = pluralStringResource(R.plurals.ChatsSettingsFragment__d_folder, state.folderCount, state.folderCount),
            enabled = state.isRegisteredAndUpToDate(),
            onClick = { onEvent(ChatsSettingsEvents.ChatFoldersClicked) }
          )
        }
      }

      if (state.isPlaintextExportEnabled) {
        item {
          Dividers.Default()
        }

        if (state.plaintextExportProgress.isIdle) {
          item(key = "export_chat_history_row") {
            Rows.TextRow(
              modifier = Modifier
                .animateItem()
                .testTag(ChatsSettingsTestTags.ROW_EXPORT_CHAT_HISTORY),
              text = stringResource(R.string.ChatsSettingsFragment__export_chat_history),
              label = stringResource(R.string.ChatsSettingsFragment__export_chat_history_label),
              onClick = {
                exportBiometrics.withBiometricsAuthentication {
                  onEvent(ChatsSettingsEvents.ExportChatHistoryAuthenticated)
                }
              }
            )
          }
        } else {
          item(key = "export_chat_history_progress") {
            BackupCreationProgressRow(
              modifier = Modifier
                .animateItem()
                .testTag(ChatsSettingsTestTags.ROW_EXPORT_PROGRESS),
              progress = state.plaintextExportProgress,
              isRemote = false,
              onCancel = { onEvent(ChatsSettingsEvents.CancelInFlightExportClicked) }
            )
          }
        }
      }

      item {
        Dividers.Default()
      }

      item {
        Texts.SectionHeader(stringResource(R.string.ChatsSettingsFragment__keyboard))
      }

      item {
        Rows.ToggleRow(
          modifier = Modifier.testTag(ChatsSettingsTestTags.ROW_USE_SYSTEM_EMOJI),
          text = stringResource(R.string.preferences_advanced__use_system_emoji),
          enabled = state.isRegisteredAndUpToDate(),
          checked = state.useSystemEmoji,
          onCheckChanged = { onEvent(ChatsSettingsEvents.UseSystemEmojiChanged(it)) }
        )
      }

      item {
        Rows.ToggleRow(
          modifier = Modifier.testTag(ChatsSettingsTestTags.ROW_ENTER_KEY_SENDS),
          text = stringResource(R.string.ChatsSettingsFragment__send_with_enter),
          enabled = state.isRegisteredAndUpToDate(),
          checked = state.enterKeySends,
          onCheckChanged = { onEvent(ChatsSettingsEvents.EnterKeySendsChanged(it)) }
        )
      }

      // JW: added ------------------------------------------------------------
      item {
        Dividers.Default()
      }

      item {
        Texts.SectionHeader(stringResource(R.string.preferences_chats__backups))
      }

      item {
        Rows.TextRow(
          text = stringResource(R.string.preferences_chats__chat_backups),
          label = stringResource(if (state.localBackupsEnabled || state.legacyLocalBackupEnabled) R.string.arrays__enabled else R.string.arrays__disabled),
          enabled = true,
          //onClick = { onEvent(ChatsSettingsEvents.ChatBackupClicked) } // causes a crash
        )
      }

      if (Build.VERSION.SDK_INT < 30) {
        item {
          Rows.ToggleRow(
            text = stringResource(R.string.preferences_chats__chat_backups_removable),
            label = stringResource(R.string.preferences_chats__backup_chats_to_removable_storage),
            checked = state.chatBackupsLocation,
            onCheckChanged = { onEvent(ChatsSettingsEvents.SetChatBackupLocationChanged(it)) }
          )
        }
      } else {
          item {
            Rows.TextRow(
              text = stringResource(R.string.preferences_chats__chat_backups_location_tap_to_change),
              label = if (state.chatBackupsLocationApi30 == "") stringResource(R.string.preferences_storage__none) else state.chatBackupsLocationApi30,
              onClick = { backupDirLauncher.launch(Unit) }
            )
          }
      }

      item {
        Rows.ToggleRow(
          text = stringResource(R.string.preferences_chats__chat_backups_zipfile),
          label = stringResource(R.string.preferences_chats__backup_chats_to_encrypted_zipfile),
          checked = state.chatBackupZipfile,
          onCheckChanged = { onEvent(ChatsSettingsEvents.SetChatBackupZipfile(it)) }
        )
      }

      item {
        Rows.ToggleRow(
          text = stringResource(R.string.preferences_chats__chat_backups_zipfile_plain),
          label = stringResource(R.string.preferences_chats__backup_chats_to_encrypted_zipfile_plain),
          checked = state.chatBackupZipfilePlain,
          onCheckChanged = { onEvent(ChatsSettingsEvents.SetChatBackupZipfilePlain(it)) }
        )
      }

      item {
        Dividers.Default()
      }
      
      item {
        Texts.SectionHeader(stringResource(R.string.preferences_chats__control_message_deletion))
      }

      item {
        Rows.ToggleRow(
          text = stringResource(R.string.preferences_chats__chat_keep_view_once_messages),
          label = stringResource(R.string.preferences_chats__keep_view_once_messages_summary),
          checked = state.keepViewOnceMessages,
          onCheckChanged = { onEvent(ChatsSettingsEvents.SetKeepViewOnceMessages(it)) }
        )
      }

      item {
        Rows.ToggleRow(
          text = stringResource(R.string.preferences_chats__chat_ignore_remote_delete),
          label = stringResource(R.string.preferences_chats__chat_ignore_remote_delete_summary),
          checked = state.ignoreRemoteDelete,
          onCheckChanged = { onEvent(ChatsSettingsEvents.SetIgnoreRemoteDelete(it)) }
        )
      }

      item {
        Rows.ToggleRow(
          text = stringResource(R.string.preferences_chats__chat_ignore_admin_delete),
          label = stringResource(R.string.preferences_chats__chat_ignore_admin_delete_summary),
          checked = state.ignoreAdminDelete,
          onCheckChanged = { onEvent(ChatsSettingsEvents.SetIgnoreAdminDelete(it)) }
        )
      }

      item {
        Rows.ToggleRow(
          text = stringResource(R.string.preferences_chats__delete_media_only),
          label = stringResource(R.string.preferences_chats__delete_media_only_summary),
          checked = state.deleteMediaOnly,
          onCheckChanged = { onEvent(ChatsSettingsEvents.SetDeleteMediaOnly(it)) }
        )
      }

      item {
        Dividers.Default()
      }
      
      item {
        Texts.SectionHeader(stringResource(R.string.preferences_chats__group_control))
      }

      item {
        Rows.RadioListRow(
          text = stringResource(R.string.preferences_chats__who_can_add_you_to_groups),
          labels = stringArrayResource(R.array.pref_group_add_entries),
          values = stringArrayResource(R.array.pref_group_add_values),
          selectedValue = state.whoCanAddYouToGroups,
          onSelected = { onEvent(ChatsSettingsEvents.SetWhoCanAddYouToGroups(it)) }
        )
      }

      item {
        Dividers.Default()
      }
      
      item {
        Texts.SectionHeader(stringResource(R.string.preferences_chats__google_map_type))
      }

      item {
        Rows.RadioListRow(
          text = stringResource(R.string.preferences__map_type),
          labels = stringArrayResource(R.array.pref_map_type_entries),
          values = stringArrayResource(R.array.pref_map_type_values),
          selectedValue = state.googleMapType,
          onSelected = { onEvent(ChatsSettingsEvents.SetGoogleMapType(it)) }
        )
      }
     // ----------------------------------------------------------------------
    }
  }

  if (state.isPlaintextExportEnabled) {
    ChatExportDialogs(
      state = state.chatExportState,
      onEvent = onEvent
    )
  }
}

@PreviewWrapper(SignalPreviewWrapper::class)
@DayNightPreviews
@Composable
private fun ChatsSettingsScreenPreview() {
  ChatsSettingsScreen(
    state = chatsSettingsPreviewState,
    onEvent = {}
  )
}

internal val chatsSettingsPreviewState = ChatsSettingsState(
  generateLinkPreviews = true,
  useAddressBook = true,
  keepMutedChatsArchived = true,
  useSystemEmoji = false,
  enterKeySends = false,
  localBackupsEnabled = true,
  folderCount = 1,
  userUnregistered = false,
  clientDeprecated = false,
  isPlaintextExportEnabled = true,
  plaintextExportProgress = BackupCreationProgress.Idle
  // JW: added
  ,
  legacyLocalBackupEnabled = false,
  chatBackupsLocation = false,
  chatBackupsLocationApi30 = "Disabled",
  chatBackupZipfile = false,
  chatBackupZipfilePlain = false,
  keepViewOnceMessages = false,
  ignoreRemoteDelete = false,
  ignoreAdminDelete = false,
  deleteMediaOnly = false,
  googleMapType = "normal",
  whoCanAddYouToGroups = "nonblocked",
  generateLinkPreviewImages = true
)
