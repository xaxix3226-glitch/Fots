package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.NameValidationResult
import com.example.domain.model.Nation
import com.example.domain.model.Position
import com.example.ui.CreatePlayerFormState
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.RoseErrorBorder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePlayerScreen(
  form: CreatePlayerFormState,
  nations: List<Nation>,
  isExistingSaveDamaged: Boolean,
  onFirstNameChanged: (String) -> Unit,
  onLastNameChanged: (String) -> Unit,
  onNationSelected: (String) -> Unit,
  onHometownSelected: (String) -> Unit,
  onPositionSelected: (Position) -> Unit,
  onCreateClicked: () -> Unit,
  onDismissOverwriteDialog: () -> Unit,
  onConfirmOverwrite: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val focusManager = LocalFocusManager.current
  var showNationDialog by remember { mutableStateOf(false) }
  var showHometownDialog by remember { mutableStateOf(false) }
  var showPositionDialog by remember { mutableStateOf(false) }

  val selectedNation = nations.firstOrNull { it.id == form.selectedNationId }
  val availableHometowns = selectedNation?.hometowns.orEmpty()

  val selectedNationLabel = nations.firstOrNull { it.id == form.selectedNationId }?.displayWithFlag
  val firstNameErrorRes =
    if (form.firstNameTouched) {
      when (form.firstNameValidation) {
        is NameValidationResult.Valid -> null
        is NameValidationResult.TooShort -> R.string.error_name_part_required
        is NameValidationResult.TooLong -> R.string.error_name_part_too_long
        is NameValidationResult.InvalidCharacters -> R.string.error_name_invalid_chars
        is NameValidationResult.MissingLetter -> R.string.error_name_missing_letter
      }
    } else {
      null
    }
  val lastNameErrorRes =
    if (form.lastNameTouched) {
      when (form.lastNameValidation) {
        is NameValidationResult.Valid -> null
        is NameValidationResult.TooShort -> R.string.error_name_part_required
        is NameValidationResult.TooLong -> R.string.error_name_part_too_long
        is NameValidationResult.InvalidCharacters -> R.string.error_name_invalid_chars
        is NameValidationResult.MissingLetter -> R.string.error_name_missing_letter
      }
    } else {
      null
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_create_player_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("create_player_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surface,
          ),
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        OutlinedTextField(
          value = form.firstNameInput,
          onValueChange = onFirstNameChanged,
          singleLine = true,
          label = { Text(text = stringResource(id = R.string.label_first_name)) },
          isError = firstNameErrorRes != null,
          supportingText =
            if (firstNameErrorRes != null) {
              { Text(text = stringResource(id = firstNameErrorRes)) }
            } else {
              null
            },
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.Words,
              imeAction = ImeAction.Next,
            ),
          shape = MaterialTheme.shapes.medium,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = NavyOutline,
              focusedLabelColor = MaterialTheme.colorScheme.primary,
              unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
              cursorColor = MaterialTheme.colorScheme.primary,
              focusedTextColor = MaterialTheme.colorScheme.onBackground,
              unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
              errorBorderColor = MaterialTheme.colorScheme.error,
              errorLabelColor = MaterialTheme.colorScheme.error,
              errorSupportingTextColor = MaterialTheme.colorScheme.error,
            ),
          modifier =
            Modifier
              .fillMaxWidth()
              .testTag("first_name_input"),
        )

        OutlinedTextField(
          value = form.lastNameInput,
          onValueChange = onLastNameChanged,
          singleLine = true,
          label = { Text(text = stringResource(id = R.string.label_last_name)) },
          isError = lastNameErrorRes != null,
          supportingText =
            if (lastNameErrorRes != null) {
              { Text(text = stringResource(id = lastNameErrorRes)) }
            } else {
              null
            },
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.Words,
              imeAction = ImeAction.Done,
            ),
          keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
          shape = MaterialTheme.shapes.medium,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = NavyOutline,
              focusedLabelColor = MaterialTheme.colorScheme.primary,
              unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
              cursorColor = MaterialTheme.colorScheme.primary,
              focusedTextColor = MaterialTheme.colorScheme.onBackground,
              unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
              errorBorderColor = MaterialTheme.colorScheme.error,
              errorLabelColor = MaterialTheme.colorScheme.error,
              errorSupportingTextColor = MaterialTheme.colorScheme.error,
            ),
          modifier =
            Modifier
              .fillMaxWidth()
              .testTag("last_name_input"),
        )

        ChooserField(
          label = stringResource(id = R.string.label_nationality),
          value = selectedNationLabel,
          placeholder = stringResource(id = R.string.placeholder_select_nationality),
          onClick = {
            focusManager.clearFocus()
            showNationDialog = true
          },
          testTag = "nationality_picker",
        )

        ChooserField(
          label = stringResource(id = R.string.label_hometown),
          value = form.selectedHometown,
          placeholder =
            stringResource(
              id =
                if (selectedNation != null) {
                  R.string.placeholder_select_hometown
                } else {
                  R.string.placeholder_select_country_first
                }
            ),
          onClick = {
            if (availableHometowns.isNotEmpty()) {
              focusManager.clearFocus()
              showHometownDialog = true
            }
          },
          enabled = selectedNation != null && availableHometowns.isNotEmpty(),
          testTag = "hometown_picker",
        )

        ChooserField(
          label = stringResource(id = R.string.label_position),
          value = form.selectedPosition?.name,
          placeholder = stringResource(id = R.string.placeholder_select_position),
          onClick = {
            focusManager.clearFocus()
            showPositionDialog = true
          },
          testTag = "position_picker",
        )

        if (form.saveError != null) {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, RoseErrorBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = form.saveError,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(16.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
          onClick = {
            focusManager.clearFocus()
            onCreateClicked()
          },
          enabled = form.isFormValid && !form.isSaving,
          shape = MaterialTheme.shapes.medium,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
              disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 52.dp)
              .testTag("create_player_button"),
        ) {
          Text(
            text = stringResource(id = R.string.action_create),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }

  if (showNationDialog) {
    ChooserDialog(
      title = stringResource(id = R.string.dialog_title_nationality),
      items = nations,
      itemLabel = { it.displayWithFlag },
      isSelected = { it.id == form.selectedNationId },
      onSelect = {
        onNationSelected(it.id)
        showNationDialog = false
      },
      onDismiss = { showNationDialog = false },
    )
  }

  if (showHometownDialog) {
    ChooserDialog(
      title = stringResource(id = R.string.dialog_title_hometown),
      items = availableHometowns,
      itemLabel = { it },
      isSelected = { it == form.selectedHometown },
      onSelect = {
        onHometownSelected(it)
        showHometownDialog = false
      },
      onDismiss = { showHometownDialog = false },
    )
  }

  if (showPositionDialog) {
    ChooserDialog(
      title = stringResource(id = R.string.dialog_title_position),
      items = Position.entries,
      itemLabel = { it.name },
      isSelected = { it == form.selectedPosition },
      onSelect = {
        onPositionSelected(it)
        showPositionDialog = false
      },
      onDismiss = { showPositionDialog = false },
    )
  }

  if (form.showOverwriteDialog) {
    AlertDialog(
      onDismissRequest = onDismissOverwriteDialog,
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text =
            stringResource(
              id =
                if (isExistingSaveDamaged) {
                  R.string.dialog_overwrite_damaged_title
                } else {
                  R.string.dialog_overwrite_title
                }
            ),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        Text(
          text =
            stringResource(
              id =
                if (isExistingSaveDamaged) {
                  R.string.dialog_overwrite_damaged_body
                } else {
                  R.string.dialog_overwrite_body
                }
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      dismissButton = {
        TextButton(onClick = onDismissOverwriteDialog) {
          Text(
            text = stringResource(id = R.string.action_cancel),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = onConfirmOverwrite,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.testTag("confirm_overwrite_button"),
        ) {
          Text(
            text =
              stringResource(
                id =
                  if (isExistingSaveDamaged) {
                    R.string.action_backup_and_create
                  } else {
                    R.string.action_replace_and_create
                  }
              )
          )
        }
      },
    )
  }
}

@Composable
private fun ChooserField(
  label: String,
  value: String?,
  placeholder: String,
  onClick: () -> Unit,
  testTag: String,
  enabled: Boolean = true,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color =
        if (enabled) {
          MaterialTheme.colorScheme.onSurfaceVariant
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        },
    )
    Surface(
      shape = MaterialTheme.shapes.medium,
      color =
        if (enabled) {
          MaterialTheme.colorScheme.surface
        } else {
          MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
        },
      border = BorderStroke(1.dp, if (enabled) NavyOutline else NavyOutline.copy(alpha = 0.5f)),
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 56.dp)
          .clickable(enabled = enabled, onClick = onClick)
          .testTag(testTag),
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = value ?: placeholder,
          style = MaterialTheme.typography.bodyLarge,
          color =
            if (value != null) {
              MaterialTheme.colorScheme.onBackground
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.72f else 0.45f)
            },
        )
        Icon(
          imageVector = Icons.Default.KeyboardArrowDown,
          contentDescription = stringResource(id = R.string.content_desc_open_chooser),
          tint =
            if (enabled) {
              MaterialTheme.colorScheme.onSurfaceVariant
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            },
        )
      }
    }
  }
}

@Composable
private fun <T> ChooserDialog(
  title: String,
  items: List<T>,
  itemLabel: (T) -> String,
  isSelected: (T) -> Boolean,
  onSelect: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      LazyColumn(
        modifier = Modifier.heightIn(max = 360.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        items(items) { item ->
          val selected = isSelected(item)
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { onSelect(item) }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = itemLabel(item),
              style = MaterialTheme.typography.bodyLarge,
              color =
                if (selected) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurface
                },
            )
            if (selected) {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(
          text = stringResource(id = R.string.action_cancel),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
  )
}
