package io.github.rj_4.spendcairn

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import io.github.rj_4.spendcairn.ui.status.ServerStatusRoute
import io.github.rj_4.spendcairn.ui.status.ServerStatusViewModel
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * The only activity of the app. It draws the theme and the current screen.
 */
class MainActivity : ComponentActivity() {
    private val viewModel: ServerStatusViewModel by viewModels {
        ServerStatusViewModel.factory(BuildConfig.SERVER_URL)
    }

    // Nothing to do with the answer: the screen checks the server again when it is back in front.
    private val askForPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    /**
     * Shows the screen.
     *
     * Throws no exceptions.
     *
     * @param savedInstanceState state from an earlier instance, or `null` on a fresh start.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TaxiTheme {
                ServerStatusRoute(viewModel)
            }
        }
        if (savedInstanceState == null) askForLocalNetworkAccess()
    }

    /**
     * Android 17 and later block the address of the PC until the user allows "nearby devices". Only
     * the test version talks to the PC.
     *
     * Throws no exceptions.
     */
    private fun askForLocalNetworkAccess() {
        if (!BuildConfig.DEBUG || Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) return
        val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
        if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            askForPermission.launch(permission)
        }
    }
}
