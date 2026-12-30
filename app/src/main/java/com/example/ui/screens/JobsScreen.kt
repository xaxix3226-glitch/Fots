package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.JOB_MIN_AGE
import com.example.domain.model.JobDefinition
import com.example.domain.model.SaveGame
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavyOutlineSubtle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsScreen(
  save: SaveGame,
  allJobs: List<JobDefinition>,
  isBusy: Boolean,
  onAcceptJob: (JobDefinition) -> Unit,
  onQuitJob: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val jobById = allJobs.associateBy { it.id }
  val activeJob = save.activeJobId?.let { jobById[it] }
  val offerJobs = save.jobOffers.mapNotNull { jobById[it] }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(id = R.string.screen_jobs_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("jobs_back_button"),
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
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 24.dp, vertical = 14.dp),
          contentAlignment = Alignment.Center,
        ) {
          OutlinedButton(
            onClick = onBack,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, NavyOutline),
            colors =
              ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onBackground,
              ),
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .heightIn(min = 48.dp)
                .testTag("jobs_done_button"),
          ) {
            Text(
              text = stringResource(id = R.string.action_done),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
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
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Current job card
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border =
            BorderStroke(
              1.dp,
              if (activeJob != null) MaterialTheme.colorScheme.primary else NavyOutlineSubtle,
            ),
          modifier = Modifier.fillMaxWidth().testTag("current_job_card"),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = stringResource(id = R.string.label_current_job),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
            if (activeJob == null) {
              Text(
                text = stringResource(id = R.string.label_job_none),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              Text(
                text = activeJob.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  stringResource(
                    id = R.string.label_job_meta_format,
                    activeJob.slots,
                    activeJob.monthlyPay,
                    activeJob.energyPerSlot,
                  ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (activeJob.monthlyLeadershipGain > 0.0) {
                Text(
                  text = stringResource(id = R.string.label_job_leadership_bonus),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              OutlinedButton(
                onClick = onQuitJob,
                enabled = !isBusy,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, NavyOutline),
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                  ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("job_quit_button"),
              ) {
                Text(
                  text = stringResource(id = R.string.action_quit_job),
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }
          }
        }

        if (save.player.age < JOB_MIN_AGE) {
          Text(
            text = stringResource(id = R.string.label_jobs_age_locked),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Text(
            text = stringResource(id = R.string.label_job_offers),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (offerJobs.isEmpty()) {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, NavyOutlineSubtle),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = stringResource(id = R.string.label_job_no_offers),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
              )
            }
          } else {
            offerJobs.forEach { job ->
              val isCurrent = save.activeJobId == job.id
              val meetsSchool = save.player.school >= job.minSchool
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, NavyOutlineSubtle),
                modifier = Modifier.fillMaxWidth().testTag("job_offer_${job.id}"),
              ) {
                Column(
                  modifier = Modifier.padding(20.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = job.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text =
                      stringResource(
                        id = R.string.label_job_meta_format,
                        job.slots,
                        job.monthlyPay,
                        job.energyPerSlot,
                      ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  if (job.minSchool > 0) {
                    Text(
                      text = stringResource(id = R.string.label_job_min_school_format, job.minSchool),
                      style = MaterialTheme.typography.bodySmall,
                      color =
                        if (meetsSchool) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.error,
                    )
                  }
                  if (job.monthlyLeadershipGain > 0.0) {
                    Text(
                      text = stringResource(id = R.string.label_job_leadership_bonus),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                  Button(
                    onClick = { onAcceptJob(job) },
                    enabled = !isBusy && !isCurrent && meetsSchool,
                    shape = MaterialTheme.shapes.medium,
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                      ),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("job_accept_${job.id}"),
                  ) {
                    Text(
                      text =
                        if (isCurrent) stringResource(id = R.string.label_current_job)
                        else stringResource(id = R.string.action_accept_job),
                      style = MaterialTheme.typography.labelLarge,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
