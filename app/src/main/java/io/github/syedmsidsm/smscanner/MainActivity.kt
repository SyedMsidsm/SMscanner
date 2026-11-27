package io.github.syedmsidsm.smscanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.syedmsidsm.smscanner.ui.MainViewModel
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.screens.benchmark.BenchmarkScreen
import io.github.syedmsidsm.smscanner.ui.screens.crash.CrashReportDialog
import io.github.syedmsidsm.smscanner.ui.screens.home.HomeEmptyScreen
import io.github.syedmsidsm.smscanner.ui.screens.lookbook.LookBookScreen
import io.github.syedmsidsm.smscanner.ui.screens.opening.OpeningScreen
import io.github.syedmsidsm.smscanner.ui.screens.welcome.WelcomeScreen

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.factory((application as SMscannerApp).container)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* If denied, SMscanner shows an in-app update banner on Home in Block 12 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { !viewModel.uiState.value.loaded }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            if (!state.loaded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0C0C0C)),
                )
                return@setContent
            }

            HoloTheme(appTheme = state.settings.theme) {
                val navController = rememberNavController()
                val startDestination = if (state.settings.firstRunDone) ROUTE_HOME else ROUTE_OPENING

                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                ) {
                    composable(ROUTE_OPENING) {
                        OpeningScreen(
                            onFinished = {
                                navController.navigate(ROUTE_WELCOME) {
                                    popUpTo(ROUTE_OPENING) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable(ROUTE_WELCOME) {
                        WelcomeScreen(
                            onSkip = { updateCheck ->
                                viewModel.completeFirstRun(updateCheck)
                                navController.navigate(ROUTE_HOME) {
                                    popUpTo(ROUTE_WELCOME) { inclusive = true }
                                }
                            },
                            onFinish = { updateCheck ->
                                viewModel.completeFirstRun(updateCheck)
                                if (BuildConfig.IS_GITHUB_FLAVOR && updateCheck) {
                                    requestNotificationPermissionIfNeeded()
                                }
                                navController.navigate(ROUTE_HOME) {
                                    popUpTo(ROUTE_WELCOME) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable(ROUTE_HOME) {
                        HomeEmptyScreen(
                            onOpenDebugLookBook = {
                                if (BuildConfig.DEBUG) {
                                    navController.navigate(ROUTE_LOOKBOOK)
                                }
                            },
                        )
                    }
                    if (BuildConfig.DEBUG) {
                        composable(ROUTE_LOOKBOOK) {
                            LookBookScreen(
                                onClose = { navController.popBackStack() },
                                onOpenBenchmark = { navController.navigate(ROUTE_BENCHMARK) },
                                onTriggerTestCrash = {
                                    throw IllegalStateException("SMscanner debug test crash")
                                },
                            )
                        }
                        composable(ROUTE_BENCHMARK) {
                            BenchmarkScreen(
                                onClose = { navController.popBackStack() },
                                onExportCsv = { csv -> sharePlainText(getString(R.string.benchmark_csv_subject), csv) },
                            )
                        }
                    }
                }

                val pendingCrash = state.pendingCrashReport
                if (pendingCrash != null) {
                    CrashReportDialog(
                        onDismiss = { viewModel.dismissCrashReport() },
                        onSend = {
                            viewModel.dismissCrashReport()
                            shareCrashReport(pendingCrash)
                        },
                    )
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun shareCrashReport(reportText: String) {
        sharePlainText(getString(R.string.crash_share_subject), reportText)
    }

    private fun sharePlainText(subject: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(sendIntent, subject))
    }

    companion object {
        private const val ROUTE_OPENING = "opening"
        private const val ROUTE_WELCOME = "welcome"
        private const val ROUTE_HOME = "home"
        private const val ROUTE_LOOKBOOK = "lookbook"
        private const val ROUTE_BENCHMARK = "benchmark"
    }
}
