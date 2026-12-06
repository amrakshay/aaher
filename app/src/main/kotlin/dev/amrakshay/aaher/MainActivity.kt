package dev.amrakshay.aaher

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.amrakshay.aaher.data.AaherRepository
import dev.amrakshay.aaher.ui.capture.CaptureScreen
import dev.amrakshay.aaher.ui.capture.CaptureViewModel
import dev.amrakshay.aaher.ui.function.NewFunctionScreen
import dev.amrakshay.aaher.ui.home.HomeScreen
import dev.amrakshay.aaher.ui.home.HomeViewModel
import dev.amrakshay.aaher.ui.theme.AaherTheme
import kotlinx.coroutines.launch

private const val HOME = "home"
private const val NEW_FUNCTION = "new-function"
private const val CAPTURE = "capture/{functionId}"

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = AaherRepository.get(this)

        setContent {
            AaherTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AaherApp(repo)
                }
            }
        }
    }
}

@Composable
private fun AaherApp(repo: AaherRepository) {
    val nav = rememberNavController()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    NavHost(navController = nav, startDestination = HOME) {

        composable(HOME) {
            val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(repo))
            HomeScreen(
                viewModel = vm,
                onOpenFunction = { id -> nav.navigate("capture/$id") },
                onNewFunction = { nav.navigate(NEW_FUNCTION) },
            )
        }

        composable(NEW_FUNCTION) {
            NewFunctionScreen(onCreate = { name, prefix, date ->
                scope.launch {
                    val id = repo.createFunction(name, prefix, date)
                    nav.navigate("capture/$id") {
                        // Coming back from capture should land on Home, not on
                        // the form that would create a second function.
                        popUpTo(HOME)
                    }
                }
            })
        }

        composable(
            CAPTURE,
            arguments = listOf(navArgument("functionId") { type = NavType.LongType }),
        ) { entry ->
            val functionId = entry.arguments?.getLong("functionId") ?: return@composable
            KeepScreenOn()
            WithCameraPermission {
                val vm: CaptureViewModel = viewModel(
                    factory = CaptureViewModel.Factory(repo, functionId),
                )
                CaptureScreen(
                    viewModel = vm,
                    photos = repo.photos,
                    onDone = { nav.popBackStack() },
                )
            }
        }
    }
}

/**
 * The phone must not lock between two guests: the operator's hands are full and
 * nobody should be unlocking a phone with a queue waiting.
 *
 * Scoped to the capture screen alone, and released when it leaves — this is the
 * reason docs/USAGE.md opens by telling you to bring a power bank.
 */
@Composable
private fun KeepScreenOn() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? ComponentActivity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

/**
 * Asks for the camera the first time the capture screen opens.
 *
 * This is the only permission the app ever requests. If it is refused the screen
 * says so plainly rather than looping the dialog: the operator may not be the
 * phone's owner, and a dialog they cannot answer is worse than a sentence.
 */
@Composable
private fun WithCameraPermission(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var asked by remember { mutableStateOf(false) }

    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { result -> granted = result; asked = true }

    DisposableEffect(Unit) {
        if (!granted) launcher.launch(Manifest.permission.CAMERA)
        onDispose { }
    }

    when {
        granted -> content()
        asked -> Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Aaher needs the camera to photograph envelopes.\n\n" +
                    "It is the only permission the app asks for, and the photos never " +
                    "leave the phone — there is no network permission at all.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = { launcher.launch(Manifest.permission.CAMERA) },
                modifier = Modifier.padding(top = 20.dp),
            ) { Text("Allow the camera") }
        }
        else -> Unit
    }
}
