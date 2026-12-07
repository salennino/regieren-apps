package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ActiveToolSheet
import com.example.ui.RegierenViewModel
import com.example.ui.components.AuroraGlassBackdrop
import com.example.ui.components.HtmlLivePreviewDialog
import com.example.ui.components.ModelSelectorSheet
import com.example.ui.components.ParametersToolSheet
import com.example.ui.components.QuickToolsSheet
import com.example.ui.components.RegierenSidebarDrawerContent
import com.example.ui.components.TerXAboutToolSheet
import com.example.ui.components.WorkerStatusToolSheet
import com.example.ui.screens.SetupWizardScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.CarbonCard
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RegierenTheme
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      RegierenTheme {
        RegierenRoot()
      }
    }
  }
}

@Composable
fun RegierenRoot(viewModel: RegierenViewModel = viewModel()) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val quickPhotoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
      onResult = { uri -> if (uri != null) viewModel.attachImageUri(uri) },
    )

  BackHandler(enabled = drawerState.isOpen) {
    scope.launch { drawerState.close() }
  }

  LaunchedEffect(uiState.statusToast) {
    val toastMsg = uiState.statusToast
    if (toastMsg != null) {
      snackbarHostState.showSnackbar(toastMsg)
      viewModel.clearStatusToast()
    }
  }

  AnimatedContent(
    targetState = uiState.hasCompletedSetup,
    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
    label = "root_setup_gate",
  ) { setupDone ->
    if (!setupDone) {
      AuroraGlassBackdrop {
        Scaffold(
          containerColor = Color.Transparent,
          contentWindowInsets = WindowInsets.safeDrawing,
        ) { innerPadding ->
          Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
          ) {
            SetupWizardScreen(
              initialUserName = uiState.userName,
              initialMode = uiState.activeMode,
              initialStyle = uiState.responseStyle,
              initialModelId = uiState.selectedModelId,
              availableModels = uiState.models,
              isModelsLoading = uiState.isModelsLoading,
              modelsError = uiState.modelsError,
              workerHealth = uiState.workerHealth,
              onRescanModels = { viewModel.refreshDiagnostics(forceRefresh = true) },
              onOpenModelSheet = viewModel::openModelSheet,
              onCompleteSetup = viewModel::completeSetup,
            )
          }
        }
      }
    } else {
      ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
          ModalDrawerSheet(
            drawerContainerColor = VoidBlack,
            drawerContentColor = PureWhite,
            windowInsets = WindowInsets(0, 0, 0, 0),
          ) {
            RegierenSidebarDrawerContent(
              uiState = uiState,
              onNewChat = { viewModel.startNewSession() },
              onSelectMode = viewModel::selectMode,
              onOpenToolSheet = viewModel::openToolSheet,
              onReopenSetup = viewModel::reopenSetup,
              onOpenSession = viewModel::openSession,
              onDeleteSession = viewModel::deleteSession,
              onClearAllHistory = viewModel::clearAllHistory,
              onCloseDrawer = { scope.launch { drawerState.close() } },
            )
          }
        },
      ) {
        AuroraGlassBackdrop {
          Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
              SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                  snackbarData = data,
                  containerColor = CarbonCard,
                  contentColor = PureWhite,
                  shape = RoundedCornerShape(12.dp),
                )
              }
            },
          ) { innerPadding ->
            Box(
              modifier = Modifier.fillMaxSize().padding(innerPadding),
              contentAlignment = Alignment.TopCenter,
            ) {
              WorkspaceScreen(
                uiState = uiState,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onOpenToolsSheet = { viewModel.openToolSheet(ActiveToolSheet.TOOLS_MENU) },
                onSelectMode = viewModel::selectMode,
                onOpenModelSheet = viewModel::openModelSheet,
                onSelectModel = viewModel::selectModel,
                onRescanModels = { viewModel.refreshDiagnostics(forceRefresh = true) },
                onNewSession = { viewModel.startNewSession() },
                onUpdateComposer = viewModel::updateComposerText,
                onAttachPhoto = viewModel::attachImageUri,
                onClearAttachment = viewModel::clearPendingAttachment,
                onSend = viewModel::sendPrompt,
                onStop = viewModel::stopStreaming,
                onSelectAspectRatio = viewModel::selectAspectRatio,
                onToggleRefine = viewModel::toggleRefineImagePrompt,
                onApplyStarter = viewModel::applyStarterPrompt,
                onPreviewHtml = viewModel::openHtmlPreview,
                onSaveGeneratedImage = viewModel::saveGeneratedImageToGallery,
                onDismissError = viewModel::dismissError,
              )
            }
          }
        }
      }
    }
  }

  if (uiState.isModelSheetOpen) {
    ModelSelectorSheet(
      models = uiState.models,
      selectedModelId = uiState.selectedModelId,
      scannedImageCount = uiState.scannedImageModels.size,
      scannedKeysStats = uiState.scannedKeysStats,
      isLiveCatalogLoaded = uiState.isLiveCatalogLoaded,
      isLoading = uiState.isModelsLoading,
      errorMessage = uiState.modelsError,
      onSelectModel = viewModel::selectModel,
      onRefresh = { viewModel.refreshDiagnostics(forceRefresh = true) },
      onDismiss = viewModel::dismissModelSheet,
    )
  }

  when (uiState.activeToolSheet) {
    ActiveToolSheet.NONE -> Unit
    ActiveToolSheet.TOOLS_MENU ->
      QuickToolsSheet(
        activeMode = uiState.activeMode,
        onPickPhoto = {
          quickPhotoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        onSelectMode = viewModel::selectMode,
        onOpenSubSheet = viewModel::openToolSheet,
        onDismiss = viewModel::dismissToolSheet,
      )
    ActiveToolSheet.PARAMETERS ->
      ParametersToolSheet(
        temperature = uiState.temperature,
        maxTokens = uiState.maxTokens,
        onUpdateTemperature = viewModel::updateTemperature,
        onUpdateMaxTokens = viewModel::updateMaxTokens,
        onTestAndSync = { viewModel.refreshDiagnostics(forceRefresh = true) },
        onDismiss = viewModel::dismissToolSheet,
      )
    ActiveToolSheet.WORKER_STATUS ->
      WorkerStatusToolSheet(
        uiState = uiState,
        onRefreshDiagnostics = { viewModel.refreshDiagnostics(forceRefresh = true) },
        onDismiss = viewModel::dismissToolSheet,
      )
    ActiveToolSheet.TERX_ABOUT ->
      TerXAboutToolSheet(
        onDismiss = viewModel::dismissToolSheet,
      )
  }

  uiState.htmlPreview?.let { preview ->
    HtmlLivePreviewDialog(
      language = preview.language,
      rawCode = preview.code,
      onDismiss = viewModel::dismissHtmlPreview,
    )
  }
}
