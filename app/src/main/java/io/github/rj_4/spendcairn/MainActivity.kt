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
import io.github.rj_4.spendcairn.data.CredentialManagerGoogleSignIn
import io.github.rj_4.spendcairn.ui.session.SessionRoute
import io.github.rj_4.spendcairn.ui.session.SessionViewModel
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

/**
 * The only activity of the app. It draws the theme and the current screen.
 */
class MainActivity : ComponentActivity() {
    private val viewModel: SessionViewModel by viewModels {
        SessionViewModel.factory(this, BuildConfig.SERVER_URL, BuildConfig.VERSION_NAME)
    }

    // The first calls were blocked without the permission, so they are made again.
    private val askForPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
            if (allowed) viewModel.retry()
        }

    /**
     * Shows the screen of the session.
     *
     * Throws no exceptions.
     *
     * @param savedInstanceState state from an earlier instance, or `null` on a fresh start.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val google = CredentialManagerGoogleSignIn(this, BuildConfig.GOOGLE_CLIENT_ID)
        setContent {
            TaxiTheme {
                SessionRoute(viewModel, google, BuildConfig.VERSION_NAME)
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
